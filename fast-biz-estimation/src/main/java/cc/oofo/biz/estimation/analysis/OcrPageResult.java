package cc.oofo.biz.estimation.analysis;

public record OcrPageResult(int pageNumber, String status, String text,
        String errorMessage, long durationMs) {

    public static OcrPageResult success(int pageNumber, String text, long durationMs) {
        return new OcrPageResult(pageNumber, "SUCCESS", text, null, durationMs);
    }

    public static OcrPageResult empty(int pageNumber, long durationMs) {
        return new OcrPageResult(pageNumber, "EMPTY", "", null, durationMs);
    }

    public static OcrPageResult error(int pageNumber, String message, long durationMs) {
        return new OcrPageResult(pageNumber, "ERROR", null, message, durationMs);
    }

    public static OcrPageResult skipped(int pageNumber, String message) {
        return new OcrPageResult(pageNumber, "SKIPPED", null, message, 0);
    }
}
