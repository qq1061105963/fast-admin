package cc.oofo.biz.estimation.analysis;

import java.util.List;

public record OcrRuntimeStatus(boolean enabled, String provider, String adapterVersion,
        String runtimeVersion, String status, String message, List<String> requiredLanguages,
        List<String> availableLanguages) {

    public OcrRuntimeStatus {
        requiredLanguages = requiredLanguages == null ? List.of() : List.copyOf(requiredLanguages);
        availableLanguages = availableLanguages == null ? List.of() : List.copyOf(availableLanguages);
    }

    public static OcrRuntimeStatus disabled(String provider, String adapterVersion,
            List<String> requiredLanguages) {
        return new OcrRuntimeStatus(false, provider, adapterVersion, null, "DISABLED",
                "本地OCR未启用", requiredLanguages, List.of());
    }

    public static OcrRuntimeStatus ready(String provider, String adapterVersion,
            String runtimeVersion, List<String> languages) {
        return new OcrRuntimeStatus(true, provider, adapterVersion, runtimeVersion, "READY",
                "本地OCR可用", languages, languages);
    }

    public static OcrRuntimeStatus notReady(String provider, String adapterVersion, String message,
            List<String> requiredLanguages, List<String> availableLanguages) {
        return new OcrRuntimeStatus(true, provider, adapterVersion, null, "NOT_READY",
                message, requiredLanguages, availableLanguages);
    }
}
