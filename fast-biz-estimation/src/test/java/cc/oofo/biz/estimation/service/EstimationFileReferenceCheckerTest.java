package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import cc.oofo.biz.estimation.mapper.AnalysisSnapshotMapper;
import cc.oofo.biz.estimation.mapper.DrawingPreviewMapper;
import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.biz.estimation.mapper.QuoteTaskMapper;
import cc.oofo.system.file.entity.SysFile;

@ExtendWith(MockitoExtension.class)
class EstimationFileReferenceCheckerTest {
    @Mock private QuoteTaskMapper taskMapper;
    @Mock private AnalysisSnapshotMapper snapshotMapper;
    @Mock private HistoryPartMapper historyPartMapper;
    @Mock private DrawingPreviewMapper previewMapper;
    private EstimationFileReferenceChecker checker;

    @BeforeEach
    void setUp() {
        checker = new EstimationFileReferenceChecker(taskMapper, snapshotMapper, historyPartMapper, previewMapper);
    }

    @Test
    void protectsSuccessfulHistoryImportSourceFile() {
        when(historyPartMapper.selectCount(any())).thenReturn(0L, 1L);

        assertThat(checker.checkReference("file-1"))
                .contains("文件正被工时测算、分析快照、图纸预览、历史零件或历史导入结果引用，请先解除业务关联");
    }

    @Test
    void protectsGeneratedPreviewFile() {
        when(historyPartMapper.selectCount(any())).thenReturn(0L, 0L);
        when(previewMapper.selectCount(any())).thenReturn(1L);

        assertThat(checker.checkReference("preview-1"))
                .contains("文件正被工时测算、分析快照、图纸预览、历史零件或历史导入结果引用，请先解除业务关联");
    }

    @Test
    void protectsPersistedFormalQuoteExportByItsTaskAssociation() {
        SysFile export = new SysFile();
        export.setId("export-1");
        export.setBizType(QuoteService.EXPORT_BIZ_TYPE);
        export.setBizId("task-1");
        when(taskMapper.selectCount(any())).thenReturn(0L, 1L);

        assertThat(checker.checkReference(export))
                .contains("正式报价导出文件已作为任务审计附件留存，不能通过通用文件接口删除");
    }
}
