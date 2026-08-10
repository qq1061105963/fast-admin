package cc.oofo.biz.estimation.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import cc.oofo.biz.estimation.config.EstimationOcrProperties;

class TesseractCliOcrProviderTest {

    @Test
    void disabledConfigurationNeverStartsLocalProcess() {
        EstimationOcrProperties properties = new EstimationOcrProperties();
        List<List<String>> commands = new ArrayList<>();
        TesseractCliOcrProvider provider = new TesseractCliOcrProvider(properties,
                (command, input, timeout, maxOutputBytes) -> {
                    commands.add(command);
                    return commandResult(0, "", "", false);
                });

        OcrRuntimeStatus status = provider.status();
        OcrPageResult result = provider.recognize(1, new byte[] { 1 });

        assertThat(status.status()).isEqualTo("DISABLED");
        assertThat(result.status()).isEqualTo("SKIPPED");
        assertThat(commands).isEmpty();
    }

    @Test
    void reportsMissingRequiredLanguageWithoutRunningRecognition() {
        EstimationOcrProperties properties = enabledProperties();
        List<List<String>> commands = new ArrayList<>();
        TesseractCliOcrProvider provider = new TesseractCliOcrProvider(properties,
                (command, input, timeout, maxOutputBytes) -> {
                    commands.add(command);
                    if (command.contains("--version")) return commandResult(0, "tesseract 5.5.2", "", false);
                    return commandResult(0, "List of available languages in tessdata/:\neng\nosd\n", "", false);
                });

        OcrRuntimeStatus status = provider.status();
        OcrPageResult result = provider.recognize(1, new byte[] { 1 });

        assertThat(status.status()).isEqualTo("NOT_READY");
        assertThat(status.message()).contains("chi_sim");
        assertThat(status.availableLanguages()).containsExactlyInAnyOrder("eng", "osd");
        assertThat(result.status()).isEqualTo("SKIPPED");
        assertThat(commands).hasSize(2);
        assertThat(commands).noneMatch(command -> command.contains("stdin"));
    }

    @Test
    void usesArgumentListAndStandardInputWhenRuntimeIsReady() {
        EstimationOcrProperties properties = enabledProperties();
        List<List<String>> commands = new ArrayList<>();
        List<byte[]> inputs = new ArrayList<>();
        TesseractCliOcrProvider provider = new TesseractCliOcrProvider(properties,
                (command, input, timeout, maxOutputBytes) -> {
                    commands.add(command);
                    inputs.add(input);
                    if (command.contains("--version")) return commandResult(0, "tesseract 5.5.2", "", false);
                    if (command.contains("--list-langs")) {
                        return commandResult(0, "List of available languages in tessdata/:\nchi_sim\neng\n", "", false);
                    }
                    return commandResult(0, "图号: X20011012\n", "", false);
                });

        OcrPageResult result = provider.recognize(2, new byte[] { 3, 4, 5 });

        assertThat(result.status()).isEqualTo("SUCCESS");
        assertThat(result.text()).contains("X20011012");
        assertThat(commands.getLast()).containsExactly(
                "tesseract", "stdin", "stdout", "-l", "chi_sim+eng", "--psm", "11");
        assertThat(inputs.getLast()).containsExactly(3, 4, 5);
    }

    @Test
    void timeoutBecomesPageErrorInsteadOfUnboundedWait() {
        EstimationOcrProperties properties = enabledProperties();
        TesseractCliOcrProvider provider = new TesseractCliOcrProvider(properties,
                (command, input, timeout, maxOutputBytes) -> {
                    if (command.contains("--version")) return commandResult(0, "tesseract 5.5.2", "", false);
                    if (command.contains("--list-langs")) {
                        return commandResult(0, "chi_sim\neng\n", "", false);
                    }
                    return commandResult(-1, "", "", true);
                });

        OcrPageResult result = provider.recognize(1, new byte[] { 1 });

        assertThat(result.status()).isEqualTo("ERROR");
        assertThat(result.errorMessage()).contains("超时");
    }

    private static EstimationOcrProperties enabledProperties() {
        EstimationOcrProperties properties = new EstimationOcrProperties();
        properties.setEnabled(true);
        properties.setExecutable("tesseract");
        properties.setLanguages(List.of("chi_sim", "eng"));
        properties.setTimeout(Duration.ofSeconds(20));
        properties.setPageSegmentationMode(11);
        return properties;
    }

    private static LocalCommandRunner.CommandResult commandResult(int exitCode, String stdout,
            String stderr, boolean timedOut) {
        return new LocalCommandRunner.CommandResult(exitCode, stdout.getBytes(StandardCharsets.UTF_8),
                stderr.getBytes(StandardCharsets.UTF_8), timedOut);
    }
}
