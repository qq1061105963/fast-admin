package cc.oofo.biz.estimation.dto;

import java.util.List;

import lombok.Data;

@Data
public class QuoteStepsSaveDto {
    private List<QuoteStepDto> steps;
    private List<RemovedStep> removedSteps;

    @Data
    public static class RemovedStep {
        private String id;
        private String reason;
    }
}
