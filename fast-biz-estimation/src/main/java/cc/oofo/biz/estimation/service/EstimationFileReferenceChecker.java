package cc.oofo.biz.estimation.service;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import cc.oofo.biz.estimation.entity.AnalysisSnapshot;
import cc.oofo.biz.estimation.entity.DrawingPreview;
import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.mapper.AnalysisSnapshotMapper;
import cc.oofo.biz.estimation.mapper.DrawingPreviewMapper;
import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.biz.estimation.mapper.QuoteTaskMapper;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.spi.FileReferenceChecker;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class EstimationFileReferenceChecker implements FileReferenceChecker {
    private final QuoteTaskMapper taskMapper;
    private final AnalysisSnapshotMapper snapshotMapper;
    private final HistoryPartMapper historyPartMapper;
    private final DrawingPreviewMapper previewMapper;

    @Override
    public Optional<String> checkReference(String fileId) {
        boolean referenced = taskMapper.selectCount(Wrappers.<QuoteTask>lambdaQuery()
                .eq(QuoteTask::getDrawingFileId, fileId)) > 0
                || snapshotMapper.selectCount(Wrappers.<AnalysisSnapshot>lambdaQuery()
                        .eq(AnalysisSnapshot::getFileId, fileId)) > 0
                || historyPartMapper.selectCount(Wrappers.<HistoryPart>lambdaQuery()
                        .eq(HistoryPart::getDrawingFileId, fileId)) > 0
                || historyPartMapper.selectCount(Wrappers.<HistoryPart>lambdaQuery()
                        .eq(HistoryPart::getSourceFileId, fileId)) > 0
                || previewMapper.selectCount(Wrappers.<DrawingPreview>lambdaQuery()
                        .eq(DrawingPreview::getSourceFileId, fileId)
                        .or().eq(DrawingPreview::getPreviewFileId, fileId)) > 0;
        return referenced
                ? Optional.of("文件正被工时测算、分析快照、图纸预览、历史零件或历史导入结果引用，请先解除业务关联")
                : Optional.empty();
    }

    @Override
    public Optional<String> checkReference(SysFile file) {
        Optional<String> referenced = checkReference(file.getId());
        if (referenced.isPresent()) return referenced;
        if (QuoteService.EXPORT_BIZ_TYPE.equals(file.getBizType())
                && file.getBizId() != null && !file.getBizId().isBlank()
                && taskMapper.selectCount(Wrappers.<QuoteTask>lambdaQuery()
                        .eq(QuoteTask::getId, file.getBizId())) > 0) {
            return Optional.of("正式报价导出文件已作为任务审计附件留存，不能通过通用文件接口删除");
        }
        return Optional.empty();
    }
}
