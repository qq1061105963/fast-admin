package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import cc.oofo.biz.estimation.entity.QuoteScheme;
import cc.oofo.biz.estimation.entity.QuoteStep;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.mapper.QuoteSchemeMapper;
import cc.oofo.biz.estimation.mapper.QuoteStepMapper;
import cc.oofo.system.file.entity.SysFile;

@ExtendWith(MockitoExtension.class)
class QuoteSuggestionServiceTest {
    @Mock private QuoteSchemeMapper schemeMapper;
    @Mock private QuoteStepMapper stepMapper;
    @Mock private PricingService pricingService;
    private QuoteSuggestionService service;

    @BeforeEach
    void setUp() {
        service = new QuoteSuggestionService(schemeMapper, stepMapper, pricingService);
    }

    @Test
    void supplementsMissingFieldsDeterministicallyForAnyPdf() {
        SysFile file = new SysFile();
        file.setOriginalName("drawing.pdf");
        file.setHash("same-pdf-hash");
        QuoteTask first = new QuoteTask();
        QuoteTask second = new QuoteTask();

        BigDecimal firstConfidence = service.supplementFields(first, file, BigDecimal.ZERO);
        BigDecimal secondConfidence = service.supplementFields(second, file, null);

        assertThat(first.getPartNo()).isEqualTo("DRAWING");
        assertThat(first.getPartName()).isEqualTo("精密机械零件");
        assertThat(first.getMaterialCode()).isNotBlank();
        assertThat(first.getMaterialName()).isNotBlank();
        assertThat(first.getDimensions()).matches("\\d+x\\d+x\\d+");
        assertThat(first.getStructureFeatures()).contains("孔系");
        assertThat(first.getBlankWeightKg()).isPositive();
        assertThat(firstConfidence).isEqualByComparingTo("0.860000");
        assertThat(secondConfidence).isEqualByComparingTo(firstConfidence);
        assertThat(second.getPartNo()).isEqualTo(first.getPartNo());
        assertThat(second.getMaterialCode()).isEqualTo(first.getMaterialCode());
        assertThat(second.getDimensions()).isEqualTo(first.getDimensions());
        assertThat(second.getBlankWeightKg()).isEqualByComparingTo(first.getBlankWeightKg());
    }

    @Test
    void keepsRecognizedBusinessFieldsAndHigherConfidence() {
        QuoteTask task = new QuoteTask();
        task.setPartNo("P-001");
        task.setPartName("连接板");
        task.setMaterialCode("TA1");
        task.setMaterialName("TA1");
        task.setDimensions("132x132x1");

        BigDecimal confidence = service.supplementFields(task, new SysFile(), new BigDecimal("0.920000"));

        assertThat(task.getPartNo()).isEqualTo("P-001");
        assertThat(task.getPartName()).isEqualTo("连接板");
        assertThat(task.getMaterialCode()).isEqualTo("TA1");
        assertThat(task.getDimensions()).isEqualTo("132x132x1");
        assertThat(confidence).isEqualByComparingTo("0.920000");
    }

    @Test
    void createsNonZeroSuggestedWorkForEveryEmptySchemeAndCalculatesIt() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setDrawingFileId("file-1");
        task.setStructureFeatures("密集孔与外轮廓");
        QuoteScheme standard = scheme("scheme-1", "HISTORY_REUSE", "history-1");
        QuoteScheme optimized = scheme("scheme-2", "DIFFERENCE", "history-1");
        when(schemeMapper.selectList(any())).thenReturn(List.of(standard, optimized));
        when(stepMapper.selectList(any())).thenReturn(List.of());
        ArgumentCaptor<QuoteStep> stepCaptor = ArgumentCaptor.forClass(QuoteStep.class);

        service.generateQuotes(task);

        verify(stepMapper, times(8)).insert(stepCaptor.capture());
        assertThat(stepCaptor.getAllValues()).allSatisfy(step -> {
            assertThat(step.getRunMinutes()).isPositive();
            assertThat(step.getSetupMinutes()).isPositive();
            assertThat(step.getSourceType()).isEqualTo("SYSTEM");
        });
        assertThat(stepCaptor.getAllValues()).extracting(QuoteStep::getProcessName)
                .contains("毛坯下料", "孔系数控加工", "去毛刺与清理", "成品检验");
        assertThat(standard.getName()).isEqualTo("标准工艺方案");
        assertThat(optimized.getName()).isEqualTo("效率优化方案");
        assertThat(standard.getSourcePartId()).isEqualTo("history-1");
        assertThat(optimized.getSourcePartId()).isEqualTo("history-1");
        verify(pricingService).calculate(task, standard);
        verify(pricingService).calculate(task, optimized);
    }

    private static QuoteScheme scheme(String id, String type, String sourcePartId) {
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId(id);
        scheme.setTaskId("task-1");
        scheme.setSchemeType(type);
        scheme.setSourcePartId(sourcePartId);
        return scheme;
    }
}
