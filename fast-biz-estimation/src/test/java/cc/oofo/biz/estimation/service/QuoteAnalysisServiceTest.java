package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.TransactionStatus;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;

import cc.oofo.biz.estimation.analysis.DrawingAnalysisProvider;
import cc.oofo.biz.estimation.analysis.DrawingAnalysisInput;
import cc.oofo.biz.estimation.analysis.DrawingAnalysisResult;
import cc.oofo.biz.estimation.analysis.DrawingOcrProvider;
import cc.oofo.biz.estimation.entity.AnalysisSnapshot;
import cc.oofo.biz.estimation.entity.DrawingPreview;
import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.entity.HistoryStep;
import cc.oofo.biz.estimation.entity.QuoteScheme;
import cc.oofo.biz.estimation.entity.QuoteStep;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.entity.ReviewLog;
import cc.oofo.biz.estimation.entity.SimilarCandidate;
import cc.oofo.biz.estimation.mapper.AnalysisSnapshotMapper;
import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.biz.estimation.mapper.HistoryStepMapper;
import cc.oofo.biz.estimation.mapper.QuoteSchemeMapper;
import cc.oofo.biz.estimation.mapper.QuoteStepMapper;
import cc.oofo.biz.estimation.mapper.QuoteTaskMapper;
import cc.oofo.biz.estimation.mapper.ReviewLogMapper;
import cc.oofo.biz.estimation.mapper.SimilarCandidateMapper;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.service.SysFileService;

@ExtendWith(MockitoExtension.class)
class QuoteAnalysisServiceTest {
    @Mock private DrawingAnalysisProvider provider;
    @Mock private DrawingOcrProvider ocrProvider;
    @Mock private SysFileService fileService;
    @Mock private DrawingPreviewService previewService;
    @Mock private QuoteTaskMapper taskMapper;
    @Mock private AnalysisSnapshotMapper snapshotMapper;
    @Mock private ReviewLogMapper reviewLogMapper;
    @Mock private HistoryPartMapper historyPartMapper;
    @Mock private HistoryStepMapper historyStepMapper;
    @Mock private SimilarCandidateMapper candidateMapper;
    @Mock private QuoteSchemeMapper schemeMapper;
    @Mock private QuoteStepMapper stepMapper;
    @Mock private QuoteSuggestionService suggestionService;
    @Mock private TransactionTemplate transactionTemplate;
    private QuoteAnalysisService service;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), HistoryPartMapper.class.getName()),
                HistoryPart.class);
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), HistoryStepMapper.class.getName()),
                HistoryStep.class);
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), QuoteTaskMapper.class.getName()),
                QuoteTask.class);
        service = new QuoteAnalysisService(provider, ocrProvider, fileService, previewService, taskMapper, snapshotMapper,
                reviewLogMapper, historyPartMapper, historyStepMapper, candidateMapper, schemeMapper, stepMapper,
                suggestionService, new ObjectMapper(), transactionTemplate);
        org.mockito.Mockito.lenient().when(schemeMapper.selectList(any())).thenReturn(List.of());
    }

    @Test
    void createsTwoEditableSchemesWhenNoHistoryCandidateExists() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        when(taskMapper.selectById("task-1")).thenReturn(task);
        ArgumentCaptor<QuoteScheme> captor = ArgumentCaptor.forClass(QuoteScheme.class);

        service.rebuildAfterManualConfirmation("task-1");

        verify(schemeMapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        assertThat(captor.getAllValues()).extracting(QuoteScheme::getSchemeType)
                .containsExactly("HISTORY_REUSE", "DIFFERENCE");
    }

    @Test
    void replacingSchemeSourceClearsDerivedPricingButKeepsManualCosts() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setSelectedSchemeId("scheme-1");
        task.setSelectedSchemeType("HISTORY_REUSE");
        task.setFinalAmount(new BigDecimal("99"));
        task.setFinalUnitAmount(new BigDecimal("9.9"));
        HistoryPart source = new HistoryPart();
        source.setId("history-2");
        source.setEnabled(true);
        QuoteScheme scheme = new QuoteScheme();
        scheme.setId("scheme-1");
        scheme.setTaskId("task-1");
        scheme.setOutsourcingAmount(new BigDecimal("11"));
        scheme.setToolingAmount(new BigDecimal("12"));
        scheme.setInspectionAmount(new BigDecimal("13"));
        scheme.setOtherAmount(new BigDecimal("14"));
        scheme.setBaseProcessAmount(BigDecimal.ONE);
        scheme.setProcessingAmount(BigDecimal.ONE);
        scheme.setMaterialAmount(BigDecimal.ONE);
        scheme.setRiskAmount(BigDecimal.ONE);
        scheme.setManagementAmount(BigDecimal.ONE);
        scheme.setProfitAmount(BigDecimal.ONE);
        scheme.setUnitUntaxedAmount(BigDecimal.ONE);
        scheme.setUntaxedAmount(BigDecimal.ONE);
        scheme.setRuleVersion("RULE-V1");
        scheme.setMaterialPriceVersion("MAT-V1");
        scheme.setPricingSnapshotJson("{}");
        scheme.setSnapshotJson("{}");
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(historyPartMapper.selectById("history-2")).thenReturn(source);
        when(schemeMapper.selectList(any())).thenReturn(List.of(scheme));
        when(historyStepMapper.selectList(any())).thenReturn(List.of());

        service.replaceSchemeSource("task-1", "history-2");

        assertThat(scheme.getSourcePartId()).isEqualTo("history-2");
        assertThat(scheme.getStatus()).isEqualTo("DRAFT");
        assertThat(scheme.getBaseProcessAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(scheme.getProcessingAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(scheme.getMaterialAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(scheme.getRiskAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(scheme.getManagementAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(scheme.getProfitAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(scheme.getUnitUntaxedAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(scheme.getUntaxedAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(scheme.getRuleVersion()).isNull();
        assertThat(scheme.getMaterialPriceVersion()).isNull();
        assertThat(scheme.getPricingSnapshotJson()).isNull();
        assertThat(scheme.getSnapshotJson()).isNull();
        assertThat(scheme.getOutsourcingAmount()).isEqualByComparingTo("11");
        assertThat(scheme.getToolingAmount()).isEqualByComparingTo("12");
        assertThat(scheme.getInspectionAmount()).isEqualByComparingTo("13");
        assertThat(scheme.getOtherAmount()).isEqualByComparingTo("14");
        assertThat(task.getSelectedSchemeId()).isNull();
        assertThat(task.getFinalAmount()).isNull();
        assertThat(task.getFinalUnitAmount()).isNull();
        verify(schemeMapper).updateById(scheme);
        verify(taskMapper).updateById(task);
    }

    @Test
    void exactCandidateBuildsHistoryAndDifferenceSchemesWithTraceableSteps() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setPartNo("P-001");
        task.setMaterialCode("AL6061");
        task.setDimensions("100x50");
        HistoryPart source = new HistoryPart();
        source.setId("history-1");
        source.setPartNo("P-001");
        source.setMaterialCode("45STEEL");
        source.setDimensions("90x50");
        source.setEnabled(true);
        HistoryStep historyStep = new HistoryStep();
        historyStep.setId("history-step-1");
        historyStep.setSeqNo(1);
        historyStep.setProcessName("数控铣");
        historyStep.setRunMinutes(new BigDecimal("12"));
        historyStep.setSetupMinutes(new BigDecimal("30"));
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(historyPartMapper.selectList(any())).thenReturn(List.of(source));
        when(historyStepMapper.selectList(any())).thenReturn(List.of(historyStep));
        AtomicInteger sequence = new AtomicInteger();
        when(schemeMapper.insert(any(QuoteScheme.class))).thenAnswer(invocation -> {
            QuoteScheme scheme = invocation.getArgument(0);
            scheme.setId("scheme-" + sequence.incrementAndGet());
            return 1;
        });
        ArgumentCaptor<SimilarCandidate> candidateCaptor =
                ArgumentCaptor.forClass(SimilarCandidate.class);
        ArgumentCaptor<QuoteStep> stepCaptor = ArgumentCaptor.forClass(QuoteStep.class);

        service.rebuildAfterManualConfirmation("task-1");

        verify(candidateMapper).insert(candidateCaptor.capture());
        assertThat(candidateCaptor.getValue().getScore()).isEqualByComparingTo(BigDecimal.ONE);
        assertThat(candidateCaptor.getValue().getSelected()).isTrue();
        verify(stepMapper, org.mockito.Mockito.times(2)).insert(stepCaptor.capture());
        assertThat(stepCaptor.getAllValues()).extracting(QuoteStep::getSourceType)
                .containsExactly("HISTORY", "REVIEW_REQUIRED");
        assertThat(stepCaptor.getAllValues().getFirst().getConfidence()).isEqualByComparingTo(BigDecimal.ONE);
        QuoteStep difference = stepCaptor.getAllValues().get(1);
        assertThat(difference.getConfidence()).isNull();
        assertThat(difference.getChangeReason()).contains("材料差异", "尺寸差异");
    }

    @Test
    void unversionedTaskWithMultipleHistoryRevisionsReturnsCandidatesWithoutAutoSourcingSteps() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setPartNo("P-001");
        HistoryPart revisionB = new HistoryPart();
        revisionB.setId("history-b");
        revisionB.setPartNo("P-001");
        revisionB.setDrawingRevision("B");
        revisionB.setEnabled(true);
        HistoryPart revisionC = new HistoryPart();
        revisionC.setId("history-c");
        revisionC.setPartNo("P-001");
        revisionC.setDrawingRevision("C");
        revisionC.setEnabled(true);
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(historyPartMapper.selectList(any())).thenReturn(List.of(revisionB, revisionC));
        ArgumentCaptor<SimilarCandidate> candidateCaptor =
                ArgumentCaptor.forClass(SimilarCandidate.class);
        ArgumentCaptor<QuoteScheme> schemeCaptor = ArgumentCaptor.forClass(QuoteScheme.class);

        service.rebuildAfterManualConfirmation("task-1");

        verify(candidateMapper, org.mockito.Mockito.times(2)).insert(candidateCaptor.capture());
        assertThat(candidateCaptor.getAllValues()).extracting(SimilarCandidate::getSelected)
                .containsOnly(false);
        verify(schemeMapper, org.mockito.Mockito.times(2)).insert(schemeCaptor.capture());
        assertThat(schemeCaptor.getAllValues()).extracting(QuoteScheme::getSourcePartId).containsOnlyNulls();
        verify(stepMapper, never()).insert(any(QuoteStep.class));
    }

    @Test
    void samePartNumberWithDifferentDrawingRevisionRequiresManualConfirmation() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setPartNo("P-001");
        task.setDrawingRevision("C");
        HistoryPart source = new HistoryPart();
        source.setId("history-1");
        source.setPartNo("P-001");
        source.setDrawingRevision("B");
        source.setEnabled(true);
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(historyPartMapper.selectList(any())).thenReturn(List.of(source));
        ArgumentCaptor<SimilarCandidate> candidateCaptor =
                ArgumentCaptor.forClass(SimilarCandidate.class);
        ArgumentCaptor<QuoteScheme> schemeCaptor = ArgumentCaptor.forClass(QuoteScheme.class);

        service.rebuildAfterManualConfirmation("task-1");

        verify(candidateMapper).insert(candidateCaptor.capture());
        assertThat(candidateCaptor.getValue().getScore()).isEqualByComparingTo("0.850000");
        assertThat(candidateCaptor.getValue().getSelected()).isFalse();
        assertThat(candidateCaptor.getValue().getReasonSnapshot()).contains("图纸版次不同");
        verify(schemeMapper, org.mockito.Mockito.times(2)).insert(schemeCaptor.capture());
        assertThat(schemeCaptor.getAllValues()).extracting(QuoteScheme::getSourcePartId).containsOnlyNulls();
        verify(stepMapper, never()).insert(any(QuoteStep.class));
    }

    @Test
    void fullScoreSimilarPartDoesNotMasqueradeAsExactMatch() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setPartNo("TARGET-001");
        task.setPartName("连接板");
        task.setMaterialCode("AL6061");
        task.setCategory("板类");
        task.setDimensions("100x50");
        HistoryPart similar = new HistoryPart();
        similar.setId("history-1");
        similar.setPartNo("OTHER-001");
        similar.setPartName("连接板");
        similar.setMaterialCode("AL6061");
        similar.setCategory("板类");
        similar.setDimensions("100x50");
        similar.setEnabled(true);
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(historyPartMapper.selectList(any())).thenReturn(List.of(similar));
        ArgumentCaptor<SimilarCandidate> candidateCaptor =
                ArgumentCaptor.forClass(SimilarCandidate.class);

        service.rebuildAfterManualConfirmation("task-1");

        verify(candidateMapper).insert(candidateCaptor.capture());
        assertThat(candidateCaptor.getValue().getScore()).isEqualByComparingTo(BigDecimal.ONE);
        assertThat(candidateCaptor.getValue().getSelected()).isFalse();
        assertThat(candidateCaptor.getValue().getReasonSnapshot()).doesNotContain("精确匹配");
        verify(stepMapper, never()).insert(any(QuoteStep.class));
    }

    @Test
    void missingHistoryRevisionCannotAutoSourceVersionedTask() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setPartNo("P-001");
        task.setDrawingRevision("C");
        HistoryPart legacy = new HistoryPart();
        legacy.setId("history-legacy");
        legacy.setPartNo("P-001");
        legacy.setEnabled(true);
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(historyPartMapper.selectList(any())).thenReturn(List.of(legacy));
        ArgumentCaptor<SimilarCandidate> candidateCaptor =
                ArgumentCaptor.forClass(SimilarCandidate.class);

        service.rebuildAfterManualConfirmation("task-1");

        verify(candidateMapper).insert(candidateCaptor.capture());
        assertThat(candidateCaptor.getValue().getScore()).isEqualByComparingTo("0.900000");
        assertThat(candidateCaptor.getValue().getSelected()).isFalse();
        assertThat(candidateCaptor.getValue().getReasonSnapshot()).contains("历史图纸版次缺失");
        verify(stepMapper, never()).insert(any(QuoteStep.class));
    }

    @Test
    void exactCandidateRanksBeforeEqualScoreSimilarCandidate() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setPartNo("TARGET-001");
        task.setPartName("连接板");
        task.setMaterialCode("AL6061");
        task.setCategory("板类");
        task.setDimensions("100x50");
        HistoryPart similar = new HistoryPart();
        similar.setId("history-similar");
        similar.setPartNo("AAA-001");
        similar.setPartName("连接板");
        similar.setMaterialCode("AL6061");
        similar.setCategory("板类");
        similar.setDimensions("100x50");
        similar.setEnabled(true);
        HistoryPart exact = new HistoryPart();
        exact.setId("history-exact");
        exact.setPartNo("TARGET-001");
        exact.setEnabled(true);
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(historyPartMapper.selectList(any())).thenReturn(List.of(similar, exact));
        when(historyStepMapper.selectList(any())).thenReturn(List.of());
        ArgumentCaptor<SimilarCandidate> candidateCaptor =
                ArgumentCaptor.forClass(SimilarCandidate.class);

        service.rebuildAfterManualConfirmation("task-1");

        verify(candidateMapper, org.mockito.Mockito.times(2)).insert(candidateCaptor.capture());
        assertThat(candidateCaptor.getAllValues().getFirst().getHistoryPartId()).isEqualTo("history-exact");
        assertThat(candidateCaptor.getAllValues().getFirst().getSelected()).isTrue();
        assertThat(candidateCaptor.getAllValues().get(1).getSelected()).isFalse();
    }

    @Test
    void exactMatchingTrimsBusinessTextBeforeIgnoringCase() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setPartNo(" p-001 ");
        task.setDrawingRevision(" a ");
        HistoryPart exact = new HistoryPart();
        exact.setId("history-exact");
        exact.setPartNo("P-001");
        exact.setDrawingRevision("A");
        exact.setEnabled(true);
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(historyPartMapper.selectList(any())).thenReturn(List.of(exact));
        when(historyStepMapper.selectList(any())).thenReturn(List.of());
        ArgumentCaptor<SimilarCandidate> candidateCaptor =
                ArgumentCaptor.forClass(SimilarCandidate.class);

        service.rebuildAfterManualConfirmation("task-1");

        verify(candidateMapper).insert(candidateCaptor.capture());
        assertThat(candidateCaptor.getValue().getScore()).isEqualByComparingTo(BigDecimal.ONE);
        assertThat(candidateCaptor.getValue().getSelected()).isTrue();
    }

    @Test
    void candidateQueryScansAllEnabledHistoryWithoutPreScoreLimit() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setPartNo("P-001");
        task.setDrawingRevision("A");
        task.setPartName("连接板");
        task.setMaterialCode("AL6061");
        task.setCategory("板类");
        task.setDimensions("100x50");
        task.setStructureFeatures("带螺纹孔");
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(historyPartMapper.selectList(any())).thenReturn(List.of());
        ArgumentCaptor<Wrapper<HistoryPart>> partQueryCaptor = wrapperCaptor();

        service.rebuildAfterManualConfirmation("task-1");

        verify(historyPartMapper).selectList(partQueryCaptor.capture());
        assertThat(normalizedSql(partQueryCaptor.getValue()))
                .contains("enabled")
                .doesNotContain("limit", "part_no", "drawing_revision", "material_code",
                        "category", "dimensions", "part_name");
        verify(historyStepMapper, never()).selectList(any());
    }

    @Test
    void scoresCandidateBeyondLegacyFiveHundredRowBoundaryBeforeTakingTopFive() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setMaterialCode("AL6061");
        task.setPartName("精密传动轴");
        List<HistoryPart> histories = new ArrayList<>();
        for (int index = 0; index < 500; index++) {
            HistoryPart recent = new HistoryPart();
            recent.setId("history-recent-" + String.format(Locale.ROOT, "%03d", index));
            recent.setPartNo("RECENT-" + index);
            recent.setPartName("普通支架");
            recent.setMaterialCode("AL6061");
            recent.setEnabled(true);
            histories.add(recent);
        }
        HistoryPart best = new HistoryPart();
        best.setId("history-best-outside-legacy-limit");
        best.setPartNo("OLDER-BEST");
        best.setPartName("传动轴");
        best.setMaterialCode("AL6061");
        best.setEnabled(true);
        histories.add(best);
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(historyPartMapper.selectList(any())).thenAnswer(invocation -> {
            Wrapper<HistoryPart> query = invocation.getArgument(0);
            return normalizedSql(query).contains("limit500") ? histories.subList(0, 500) : histories;
        });
        ArgumentCaptor<SimilarCandidate> candidateCaptor =
                ArgumentCaptor.forClass(SimilarCandidate.class);

        service.rebuildAfterManualConfirmation("task-1");

        verify(historyPartMapper).selectList(any());
        verify(candidateMapper, org.mockito.Mockito.times(5)).insert(candidateCaptor.capture());
        assertThat(candidateCaptor.getAllValues().getFirst().getHistoryPartId())
                .isEqualTo("history-best-outside-legacy-limit");
        assertThat(candidateCaptor.getAllValues().getFirst().getScore()).isEqualByComparingTo("0.600000");
    }

    @Test
    void structureFeaturesRecallCandidateByHistoryProcessWithoutAutoSelection() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setStructureFeatures("带螺纹孔");
        HistoryPart threadPart = new HistoryPart();
        threadPart.setId("history-thread");
        threadPart.setPartNo("THREAD-001");
        threadPart.setEnabled(true);
        HistoryStep threadStep = new HistoryStep();
        threadStep.setId("step-thread");
        threadStep.setHistoryPartId("history-thread");
        threadStep.setProcessName("钻孔攻丝");
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(historyPartMapper.selectList(any())).thenReturn(List.of(threadPart));
        when(historyStepMapper.selectList(any())).thenReturn(List.of(threadStep));
        ArgumentCaptor<SimilarCandidate> candidateCaptor =
                ArgumentCaptor.forClass(SimilarCandidate.class);
        ArgumentCaptor<QuoteScheme> schemeCaptor = ArgumentCaptor.forClass(QuoteScheme.class);

        service.rebuildAfterManualConfirmation("task-1");

        verify(candidateMapper).insert(candidateCaptor.capture());
        SimilarCandidate candidate = candidateCaptor.getValue();
        assertThat(candidate.getHistoryPartId()).isEqualTo("history-thread");
        assertThat(candidate.getScore()).isPositive();
        assertThat(candidate.getSelected()).isFalse();
        assertThat(candidate.getReasonSnapshot())
                .contains("结构特征与历史工艺规则关联（需人工确认）", "孔←孔", "螺纹←攻丝");
        verify(historyPartMapper).selectList(any());
        verify(historyStepMapper).selectList(any());
        verify(schemeMapper, org.mockito.Mockito.times(2)).insert(schemeCaptor.capture());
        assertThat(schemeCaptor.getAllValues()).extracting(QuoteScheme::getSourcePartId).containsOnlyNulls();
        verify(stepMapper, never()).insert(any(QuoteStep.class));
    }

    @Test
    void matchingHistoryProcessRanksNonExactCandidateHigherWithoutAutoSelection() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setMaterialCode("AL6061");
        task.setStructureFeatures("带螺纹孔");
        HistoryPart genericPart = new HistoryPart();
        genericPart.setId("history-generic");
        genericPart.setPartNo("AAA-GENERIC");
        genericPart.setMaterialCode("AL6061");
        genericPart.setEnabled(true);
        HistoryPart threadPart = new HistoryPart();
        threadPart.setId("history-thread");
        threadPart.setPartNo("ZZZ-THREAD");
        threadPart.setMaterialCode("AL6061");
        threadPart.setEnabled(true);
        HistoryStep genericStep = new HistoryStep();
        genericStep.setHistoryPartId("history-generic");
        genericStep.setProcessName("下料");
        HistoryStep threadStep = new HistoryStep();
        threadStep.setHistoryPartId("history-thread");
        threadStep.setProcessName("钻孔攻丝");
        when(taskMapper.selectById("task-1")).thenReturn(task);
        when(historyPartMapper.selectList(any())).thenReturn(List.of(genericPart, threadPart));
        when(historyStepMapper.selectList(any())).thenReturn(List.of(genericStep, threadStep));
        ArgumentCaptor<SimilarCandidate> candidateCaptor =
                ArgumentCaptor.forClass(SimilarCandidate.class);

        service.rebuildAfterManualConfirmation("task-1");

        verify(candidateMapper, org.mockito.Mockito.times(2)).insert(candidateCaptor.capture());
        List<SimilarCandidate> candidates = candidateCaptor.getAllValues();
        assertThat(candidates.getFirst().getHistoryPartId()).isEqualTo("history-thread");
        assertThat(candidates.getFirst().getScore()).isGreaterThan(candidates.get(1).getScore());
        assertThat(candidates).extracting(SimilarCandidate::getSelected).containsOnly(false);
        assertThat(candidates.getFirst().getReasonSnapshot())
                .contains("结构特征与历史工艺规则关联（需人工确认）", "孔←孔", "螺纹←攻丝");
        verify(historyPartMapper).selectList(any());
        verify(historyStepMapper).selectList(any());
        verify(stepMapper, never()).insert(any(QuoteStep.class));
    }

    @Test
    void cancelledGenerationCannotPublishLateAnalysisResult() throws Exception {
        QuoteTask running = new QuoteTask();
        running.setId("task-1");
        running.setDrawingFileId("file-1");
        running.setAnalysisStatus(cc.oofo.biz.estimation.enums.QuoteAnalysisStatus.ANALYZING);
        running.setAnalysisGeneration(1);
        QuoteTask cancelled = new QuoteTask();
        cancelled.setId("task-1");
        cancelled.setAnalysisStatus(cc.oofo.biz.estimation.enums.QuoteAnalysisStatus.UPLOADED);
        cancelled.setAnalysisGeneration(2);
        DrawingAnalysisResult result = DrawingAnalysisResult.builder()
                .partNo("LATE-RESULT").confidence(BigDecimal.ONE).extractedText("late").build();
        DrawingPreview preview = new DrawingPreview();
        preview.setPreviewFileId("preview-1");
        when(taskMapper.selectById("task-1")).thenReturn(running, cancelled);
        when(previewService.ensurePreviews("task-1", "file-1", 1)).thenReturn(List.of(preview));
        when(provider.analyze(any(DrawingAnalysisInput.class))).thenReturn(result);
        when(provider.providerName()).thenReturn("test");
        when(provider.providerVersion()).thenReturn("v1");
        org.mockito.Mockito.doAnswer(invocation -> {
            java.util.function.Consumer<TransactionStatus> callback = invocation.getArgument(0);
            callback.accept(org.mockito.Mockito.mock(TransactionStatus.class));
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
        ArgumentCaptor<AnalysisSnapshot> snapshotCaptor = ArgumentCaptor.forClass(AnalysisSnapshot.class);

        service.analyzeAsync("task-1", 1);

        verify(previewService).ensurePreviews("task-1", "file-1", 1);
        verify(provider).analyze(org.mockito.ArgumentMatchers.argThat(input ->
                input.previews().size() == 1
                        && "preview-1".equals(input.previews().getFirst().getPreviewFileId())));
        verify(snapshotMapper).insert(snapshotCaptor.capture());
        verify(snapshotMapper).updateById(snapshotCaptor.getValue());
        assertThat(snapshotCaptor.getValue().getStatus()).isEqualTo("CANCELLED");
        verify(schemeMapper, never()).insert(any(QuoteScheme.class));
        verify(taskMapper, never()).updateById(any(QuoteTask.class));
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void concurrentCancellationWinsAtomicPublishCheckBeforeDerivedDataIsRebuilt() throws Exception {
        QuoteTask running = new QuoteTask();
        running.setId("task-1");
        running.setDrawingFileId("file-1");
        running.setAnalysisStatus(cc.oofo.biz.estimation.enums.QuoteAnalysisStatus.ANALYZING);
        running.setAnalysisGeneration(1);
        DrawingAnalysisResult result = DrawingAnalysisResult.builder()
                .partNo("LATE-RESULT").confidence(BigDecimal.ONE).extractedText("late").build();
        when(taskMapper.selectById("task-1")).thenReturn(running);
        when(taskMapper.update(any(), any())).thenReturn(0);
        when(previewService.ensurePreviews("task-1", "file-1", 1)).thenReturn(List.of());
        when(provider.analyze(any(DrawingAnalysisInput.class))).thenReturn(result);
        when(provider.providerName()).thenReturn("test");
        when(provider.providerVersion()).thenReturn("v1");
        org.mockito.Mockito.doAnswer(invocation -> {
            java.util.function.Consumer<TransactionStatus> callback = invocation.getArgument(0);
            callback.accept(org.mockito.Mockito.mock(TransactionStatus.class));
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
        ArgumentCaptor<AnalysisSnapshot> snapshotCaptor = ArgumentCaptor.forClass(AnalysisSnapshot.class);

        service.analyzeAsync("task-1", 1);

        verify(taskMapper).update(any(), any());
        verify(candidateMapper, never()).insert(any(SimilarCandidate.class));
        verify(schemeMapper, never()).insert(any(QuoteScheme.class));
        verify(snapshotMapper).updateById(snapshotCaptor.capture());
        assertThat(snapshotCaptor.getValue().getStatus()).isEqualTo("CANCELLED");
        verify(reviewLogMapper, never()).insert(any(ReviewLog.class));
    }

    @Test
    void successfulAnalysisWritesSafeBusinessTimelineEntry() throws Exception {
        QuoteTask running = runningTask();
        DrawingAnalysisResult result = DrawingAnalysisResult.builder()
                .partNo("P-001").confidence(new BigDecimal("0.900000"))
                .extractedText("raw-pdf-text-must-not-enter-review-log").build();
        when(taskMapper.selectById("task-1")).thenReturn(running);
        when(taskMapper.update(any(), any())).thenReturn(1);
        when(previewService.ensurePreviews("task-1", "file-1", 1)).thenReturn(List.of());
        when(provider.analyze(any(DrawingAnalysisInput.class))).thenReturn(result);
        when(provider.providerName()).thenReturn("test-provider");
        when(provider.providerVersion()).thenReturn("v1");
        executeTransactionsImmediately();
        ArgumentCaptor<ReviewLog> logCaptor = ArgumentCaptor.forClass(ReviewLog.class);

        service.analyzeAsync("task-1", 1);

        verify(reviewLogMapper).insert(logCaptor.capture());
        ReviewLog log = logCaptor.getValue();
        assertThat(log.getAction()).isEqualTo("ANALYSIS_SUCCESS");
        assertThat(log.getFromStatus()).isEqualTo("ANALYZING");
        assertThat(log.getToStatus()).isEqualTo("ANALYZED");
        assertThat(log.getOperatorId()).isEqualTo("SYSTEM");
        assertThat(log.getSnapshot()).contains("test-provider", "\"analysisGeneration\":1")
                .doesNotContain("raw-pdf-text-must-not-enter-review-log");
    }

    @Test
    void failedAnalysisWritesSafeBusinessTimelineEntry() throws Exception {
        QuoteTask running = runningTask();
        when(taskMapper.selectById("task-1")).thenReturn(running);
        when(taskMapper.update(any(), any())).thenReturn(1);
        when(previewService.ensurePreviews("task-1", "file-1", 1)).thenReturn(List.of());
        when(provider.analyze(any(DrawingAnalysisInput.class))).thenThrow(new BizException("解析失败"));
        when(provider.providerName()).thenReturn("test-provider");
        when(provider.providerVersion()).thenReturn("v1");
        executeTransactionsImmediately();
        ArgumentCaptor<ReviewLog> logCaptor = ArgumentCaptor.forClass(ReviewLog.class);

        service.analyzeAsync("task-1", 1);

        verify(reviewLogMapper).insert(logCaptor.capture());
        ReviewLog log = logCaptor.getValue();
        assertThat(log.getAction()).isEqualTo("ANALYSIS_FAILED");
        assertThat(log.getFromStatus()).isEqualTo("ANALYZING");
        assertThat(log.getToStatus()).isEqualTo("FAILED");
        assertThat(log.getSnapshot()).contains("test-provider", "解析失败")
                .doesNotContain("rawResult", "normalizedResult");
    }

    @Test
    void startupRecoveryInvalidatesInterruptedAnalysisGeneration() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setAnalysisStatus(cc.oofo.biz.estimation.enums.QuoteAnalysisStatus.ANALYZING);
        task.setAnalysisGeneration(3);
        AnalysisSnapshot snapshot = new AnalysisSnapshot();
        snapshot.setId("snapshot-1");
        snapshot.setStatus("RUNNING");
        when(taskMapper.selectList(any())).thenReturn(List.of(task));
        when(snapshotMapper.selectList(any())).thenReturn(List.of(snapshot));

        int recovered = service.recoverInterruptedAnalyses();

        assertThat(recovered).isEqualTo(1);
        assertThat(task.getAnalysisGeneration()).isEqualTo(4);
        assertThat(task.getAnalysisStatus())
                .isEqualTo(cc.oofo.biz.estimation.enums.QuoteAnalysisStatus.FAILED);
        assertThat(snapshot.getStatus()).isEqualTo("CANCELLED");
        assertThat(snapshot.getErrorMessage()).contains("服务重启");
        verify(taskMapper).updateById(task);
        verify(snapshotMapper).updateById(snapshot);
        ArgumentCaptor<ReviewLog> logCaptor = ArgumentCaptor.forClass(ReviewLog.class);
        verify(reviewLogMapper).insert(logCaptor.capture());
        assertThat(logCaptor.getValue().getAction()).isEqualTo("ANALYSIS_RECOVERED");
        assertThat(logCaptor.getValue().getFromStatus()).isEqualTo("ANALYZING");
        assertThat(logCaptor.getValue().getToStatus()).isEqualTo("FAILED");
    }

    @Test
    void analysisUsesDedicatedBoundedExecutor() throws Exception {
        Async async = QuoteAnalysisService.class
                .getMethod("analyzeAsync", String.class, int.class)
                .getAnnotation(Async.class);

        assertThat(async).isNotNull();
        assertThat(async.value()).isEqualTo("estimationAnalysisExecutor");
    }

    private QuoteTask runningTask() {
        QuoteTask task = new QuoteTask();
        task.setId("task-1");
        task.setDrawingFileId("file-1");
        task.setAnalysisStatus(cc.oofo.biz.estimation.enums.QuoteAnalysisStatus.ANALYZING);
        task.setAnalysisGeneration(1);
        return task;
    }

    private void executeTransactionsImmediately() {
        org.mockito.Mockito.doAnswer(invocation -> {
            java.util.function.Consumer<TransactionStatus> callback = invocation.getArgument(0);
            callback.accept(org.mockito.Mockito.mock(TransactionStatus.class));
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T> ArgumentCaptor<Wrapper<T>> wrapperCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(Wrapper.class);
    }

    private static String normalizedSql(Wrapper<?> query) {
        return query.getSqlSegment().toLowerCase(Locale.ROOT).replaceAll("[`\\s]", "");
    }
}
