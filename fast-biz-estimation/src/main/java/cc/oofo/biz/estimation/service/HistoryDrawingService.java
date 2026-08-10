package cc.oofo.biz.estimation.service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;
import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class HistoryDrawingService {
    public static final String DRAWING_BIZ_TYPE = "machining_history_drawing";
    private static final long MAX_DRAWING_SIZE = 50L * 1024 * 1024;
    private static final byte[] PNG_SIGNATURE = new byte[] {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
    };

    private final SysFileService fileService;
    private final HistoryPartMapper historyPartMapper;
    private final EstimationFileReferenceChecker fileReferenceChecker;
    private final EstimationFileCleanupService fileCleanupService;

    public void attach(String historyPartId, String fileId) {
        HistoryPart historyPart = required(historyPartId);
        if (fileId == null || fileId.isBlank()) throw new BizException("文件ID不能为空");
        SysFile file = fileService.getById(fileId);
        validate(historyPartId, file);
        String previousFileId = historyPart.getDrawingFileId();
        historyPart.setDrawingFileId(fileId);
        historyPartMapper.updateById(historyPart);
        deleteIfUnreferenced(previousFileId);
    }

    @Transactional(readOnly = true)
    public SysFile drawingFile(String historyPartId) {
        HistoryPart historyPart = required(historyPartId);
        if (historyPart.getDrawingFileId() == null || historyPart.getDrawingFileId().isBlank()) {
            throw new BizException("历史零件尚未关联图纸");
        }
        SysFile file = fileService.getById(historyPart.getDrawingFileId());
        if (file == null) throw new BizException("历史零件图纸文件不存在");
        return file;
    }

    public void detach(String historyPartId) {
        HistoryPart historyPart = required(historyPartId);
        String fileId = historyPart.getDrawingFileId();
        if (fileId == null || fileId.isBlank()) throw new BizException("历史零件尚未关联图纸");
        historyPart.setDrawingFileId(null);
        historyPartMapper.update(null, Wrappers.<HistoryPart>update()
                .eq("id", historyPartId)
                .set("drawing_file_id", null));
        deleteIfUnreferenced(fileId);
    }

    public void deleteUnattached(String historyPartId, String fileId) {
        required(historyPartId);
        if (fileId == null || fileId.isBlank()) throw new BizException("文件ID不能为空");
        SysFile file = fileService.getById(fileId);
        if (file == null) return;
        requireOwnership(historyPartId, file);
        if (fileReferenceChecker.checkReference(fileId).isPresent()) {
            throw new BizException("文件已被业务引用，不能作为未关联文件清理");
        }
        fileCleanupService.deleteAfterCommit(fileId);
    }

    void deleteIfUnreferenced(String fileId) {
        if (fileId == null || fileId.isBlank()) return;
        if (fileReferenceChecker.checkReference(fileId).isEmpty()) fileCleanupService.deleteAfterCommit(fileId);
    }

    private void validate(String historyPartId, SysFile file) {
        if (file == null) throw new BizException("文件不存在");
        requireOwnership(historyPartId, file);
        if (file.getSize() == null || file.getSize() <= 0 || file.getSize() > MAX_DRAWING_SIZE) {
            throw new BizException("历史图纸文件大小必须在50MB以内");
        }
        String ext = file.getExt() == null ? "" : file.getExt().toLowerCase();
        if (!Arrays.asList("pdf", "jpg", "jpeg", "png").contains(ext)) {
            throw new BizException("历史图纸仅支持PDF、JPG和PNG");
        }
        String expectedContentType = "pdf".equals(ext) ? "application/pdf"
                : "png".equals(ext) ? "image/png" : "image/jpeg";
        if (file.getContentType() == null || file.getContentType().isBlank()
                || !expectedContentType.equalsIgnoreCase(file.getContentType())) {
            throw new BizException("文件MIME类型与历史图纸格式不匹配");
        }
        try (InputStream input = fileService.download(file.getId())) {
            byte[] header = input.readNBytes(8);
            boolean valid = switch (ext) {
                case "pdf" -> header.length >= 5
                        && "%PDF-".equals(new String(header, 0, 5, StandardCharsets.US_ASCII));
                case "jpg", "jpeg" -> header.length >= 3
                        && header[0] == (byte) 0xff && header[1] == (byte) 0xd8
                        && header[2] == (byte) 0xff;
                case "png" -> Arrays.equals(header, PNG_SIGNATURE);
                default -> false;
            };
            if (!valid) throw new BizException("文件头与历史图纸格式不匹配");
        } catch (Exception exception) {
            throw exception instanceof BizException bizException
                    ? bizException : new BizException("读取历史图纸失败");
        }
    }

    private static void requireOwnership(String historyPartId, SysFile file) {
        if (!DRAWING_BIZ_TYPE.equals(file.getBizType())
                || !Objects.equals(historyPartId, file.getBizId())) {
            throw new BizException("文件业务归属不匹配，请使用当前历史零件ID上传");
        }
    }

    private HistoryPart required(String id) {
        HistoryPart historyPart = historyPartMapper.selectById(id);
        if (historyPart == null) throw new BizException("历史零件不存在");
        return historyPart;
    }
}
