package cc.oofo.biz.estimation.analysis;

public interface DrawingOcrProvider {
    String providerName();
    String providerVersion();
    OcrRuntimeStatus status();
    OcrPageResult recognize(int pageNumber, byte[] imageBytes);
}
