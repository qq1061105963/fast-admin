package cc.oofo.biz.estimation.analysis;

public interface DrawingAnalysisProvider {
    String providerName();
    String providerVersion();
    DrawingAnalysisResult analyze(DrawingAnalysisInput input);
}
