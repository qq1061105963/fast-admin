package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import cc.oofo.system.file.entity.SysFile;
import cn.dev33.satoken.exception.NotPermissionException;

class EstimationFileAccessPolicyTest {

    private final EstimationFileAccessPolicy policy = new EstimationFileAccessPolicy();

    @Test
    void protectsEveryEstimationFileType() {
        assertThat(policy.protectedBizTypes()).containsExactlyInAnyOrder(
                QuoteService.DRAWING_BIZ_TYPE,
                DrawingPreviewService.PREVIEW_BIZ_TYPE,
                HistoryDrawingService.DRAWING_BIZ_TYPE,
                HistoryImportService.IMPORT_BIZ_TYPE,
                QuoteService.EXPORT_BIZ_TYPE);
        assertThat(policy.supports("unknown_business")).isFalse();
    }

    @Test
    void genericDownloadAlwaysRequiresTheDedicatedBusinessEndpoint() {
        SysFile file = new SysFile();
        file.setBizType(QuoteService.DRAWING_BIZ_TYPE);

        assertThatThrownBy(() -> policy.checkGenericDownload(file))
                .isInstanceOf(NotPermissionException.class);
    }
}
