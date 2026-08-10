package cc.oofo.biz.estimation.analysis;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import cc.oofo.biz.estimation.config.EstimationOcrProperties;

@Component
public class TesseractCliOcrProvider implements DrawingOcrProvider {
    private static final String PROVIDER = "tesseract-cli-local";
    private static final String ADAPTER_VERSION = "1.0";
    private static final Pattern SAFE_LANGUAGE = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final long STATUS_CACHE_NANOS = Duration.ofSeconds(30).toNanos();

    private final EstimationOcrProperties properties;
    private final LocalCommandRunner commandRunner;
    private volatile CachedStatus cachedStatus;

    @Autowired
    public TesseractCliOcrProvider(EstimationOcrProperties properties) {
        this(properties, new ProcessLocalCommandRunner());
    }

    TesseractCliOcrProvider(EstimationOcrProperties properties, LocalCommandRunner commandRunner) {
        this.properties = properties;
        this.commandRunner = commandRunner;
    }

    @Override
    public String providerName() {
        return PROVIDER;
    }

    @Override
    public String providerVersion() {
        return ADAPTER_VERSION;
    }

    @Override
    public OcrRuntimeStatus status() {
        if (!properties.isEnabled()) {
            return OcrRuntimeStatus.disabled(PROVIDER, ADAPTER_VERSION, safeLanguages());
        }
        CachedStatus current = cachedStatus;
        long now = System.nanoTime();
        if (current != null && now < current.expiresAtNanos()) return current.status();
        synchronized (this) {
            current = cachedStatus;
            if (current != null && now < current.expiresAtNanos()) return current.status();
            OcrRuntimeStatus refreshed = inspectRuntime();
            cachedStatus = new CachedStatus(refreshed, now + STATUS_CACHE_NANOS);
            return refreshed;
        }
    }

    @Override
    public OcrPageResult recognize(int pageNumber, byte[] imageBytes) {
        long started = System.nanoTime();
        OcrRuntimeStatus runtime = status();
        if (!"READY".equals(runtime.status())) {
            return OcrPageResult.skipped(pageNumber, runtime.message());
        }
        if (imageBytes == null || imageBytes.length == 0) {
            return OcrPageResult.error(pageNumber, "OCR页面图片为空", elapsedMillis(started));
        }
        if (imageBytes.length > boundedMaxImageBytes()) {
            return OcrPageResult.error(pageNumber, "OCR页面图片超过大小限制", elapsedMillis(started));
        }
        List<String> command = List.of(properties.getExecutable(), "stdin", "stdout", "-l",
                String.join("+", runtime.requiredLanguages()), "--psm",
                String.valueOf(properties.getPageSegmentationMode()));
        try {
            LocalCommandRunner.CommandResult result = commandRunner.run(command, imageBytes,
                    boundedTimeout(), boundedMaxOutputBytes());
            long elapsed = elapsedMillis(started);
            if (result.timedOut()) return OcrPageResult.error(pageNumber, "本地OCR识别超时", elapsed);
            if (result.exitCode() != 0) {
                return OcrPageResult.error(pageNumber,
                        "本地OCR识别失败: " + safeMessage(result.stderr()), elapsed);
            }
            String text = limit(normalize(result.stdout()), 20_000);
            return text.isBlank() ? OcrPageResult.empty(pageNumber, elapsed)
                    : OcrPageResult.success(pageNumber, text, elapsed);
        } catch (Exception e) {
            return OcrPageResult.error(pageNumber,
                    "本地OCR识别失败: " + safeMessage(e.getMessage()), elapsedMillis(started));
        }
    }

    private OcrRuntimeStatus inspectRuntime() {
        List<String> required = safeLanguages();
        String configError = configurationError(required);
        if (configError != null) {
            return OcrRuntimeStatus.notReady(PROVIDER, ADAPTER_VERSION, configError, required, List.of());
        }
        try {
            LocalCommandRunner.CommandResult versionResult = commandRunner.run(
                    List.of(properties.getExecutable(), "--version"), new byte[0], boundedTimeout(), 64 * 1024);
            if (versionResult.timedOut() || versionResult.exitCode() != 0) {
                return OcrRuntimeStatus.notReady(PROVIDER, ADAPTER_VERSION,
                        "无法读取本地OCR版本", required, List.of());
            }
            LocalCommandRunner.CommandResult languagesResult = commandRunner.run(
                    List.of(properties.getExecutable(), "--list-langs"), new byte[0], boundedTimeout(), 64 * 1024);
            if (languagesResult.timedOut() || languagesResult.exitCode() != 0) {
                return OcrRuntimeStatus.notReady(PROVIDER, ADAPTER_VERSION,
                        "无法读取本地OCR语言包", required, List.of());
            }
            List<String> available = parseLanguages(languagesResult.stdout());
            List<String> missing = required.stream().filter(language -> !available.contains(language)).toList();
            if (!missing.isEmpty()) {
                return OcrRuntimeStatus.notReady(PROVIDER, ADAPTER_VERSION,
                        "缺少语言包: " + String.join(", ", missing), required, available);
            }
            String runtimeVersion = firstLine(normalize(versionResult.stdout())).replaceFirst("(?i)^tesseract\\s+", "");
            return new OcrRuntimeStatus(true, PROVIDER, ADAPTER_VERSION, runtimeVersion, "READY",
                    "本地OCR可用", required, available);
        } catch (Exception e) {
            return OcrRuntimeStatus.notReady(PROVIDER, ADAPTER_VERSION,
                    "本地OCR不可用: " + safeMessage(e.getMessage()), required, List.of());
        }
    }

    private String configurationError(List<String> languages) {
        if (properties.getExecutable() == null || properties.getExecutable().isBlank()) return "OCR可执行文件未配置";
        if (languages.isEmpty()) return "OCR语言包未配置";
        if (properties.getPageSegmentationMode() < 0 || properties.getPageSegmentationMode() > 13) {
            return "OCR页面分割模式必须在0到13之间";
        }
        return null;
    }

    private List<String> safeLanguages() {
        if (properties.getLanguages() == null) return List.of();
        return properties.getLanguages().stream().filter(language -> language != null)
                .map(String::trim).filter(language -> SAFE_LANGUAGE.matcher(language).matches())
                .distinct().toList();
    }

    private Duration boundedTimeout() {
        Duration value = properties.getTimeout();
        if (value == null || value.isNegative() || value.isZero()) return Duration.ofSeconds(30);
        return value.compareTo(Duration.ofMinutes(2)) > 0 ? Duration.ofMinutes(2) : value;
    }

    private int boundedMaxOutputBytes() {
        return Math.max(1024, Math.min(properties.getMaxOutputBytes(), 4 * 1024 * 1024));
    }

    private int boundedMaxImageBytes() {
        return Math.max(1024, Math.min(properties.getMaxImageBytes(), 12 * 1024 * 1024));
    }

    private static List<String> parseLanguages(byte[] bytes) {
        Set<String> languages = new LinkedHashSet<>();
        for (String line : normalize(bytes).split("\\R")) {
            String value = line.trim();
            if (SAFE_LANGUAGE.matcher(value).matches()) languages.add(value);
        }
        return new ArrayList<>(languages);
    }

    private static String normalize(byte[] bytes) {
        return bytes == null ? "" : normalize(new String(bytes, StandardCharsets.UTF_8));
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return value.replace('\u0000', ' ').replace("\r\n", "\n").replace('\r', '\n').trim();
    }

    private static String firstLine(String value) {
        int newline = value.indexOf('\n');
        return newline < 0 ? value : value.substring(0, newline);
    }

    private static String safeMessage(byte[] value) {
        return safeMessage(normalize(value));
    }

    private static String safeMessage(String value) {
        String normalized = normalize(value).replaceAll("\\s+", " ");
        if (normalized.isBlank()) return "未知错误";
        return normalized.length() <= 300 ? normalized : normalized.substring(0, 300);
    }

    private static String limit(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private static long elapsedMillis(long started) {
        return Duration.ofNanos(System.nanoTime() - started).toMillis();
    }

    private record CachedStatus(OcrRuntimeStatus status, long expiresAtNanos) {
    }
}
