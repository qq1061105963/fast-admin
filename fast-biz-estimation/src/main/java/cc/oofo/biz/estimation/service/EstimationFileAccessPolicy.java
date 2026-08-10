package cc.oofo.biz.estimation.service;

import java.util.Set;

import org.springframework.stereotype.Component;

import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.spi.FileAccessPolicy;
import cn.dev33.satoken.exception.NotPermissionException;

/**
 * 工时测算文件只能通过对应业务端点访问。
 */
@Component
public class EstimationFileAccessPolicy implements FileAccessPolicy {

    private static final Set<String> PROTECTED_TYPES = Set.of(
            QuoteService.DRAWING_BIZ_TYPE,
            DrawingPreviewService.PREVIEW_BIZ_TYPE,
            HistoryDrawingService.DRAWING_BIZ_TYPE,
            HistoryImportService.IMPORT_BIZ_TYPE,
            QuoteService.EXPORT_BIZ_TYPE);

    @Override
    public Set<String> protectedBizTypes() {
        return PROTECTED_TYPES;
    }

    @Override
    public void checkGenericDownload(SysFile file) {
        throw new NotPermissionException("受保护业务文件必须通过专用端点访问");
    }
}
