package cc.oofo.biz.estimation.service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import cc.oofo.biz.estimation.mapper.HistoryPartMapper;
import cc.oofo.biz.estimation.mapper.QuoteTaskMapper;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.spi.FileUploadPolicy;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class EstimationFileUploadPolicy implements FileUploadPolicy {

    private static final long MAX_DRAWING_SIZE = 50L * 1024 * 1024;
    private static final long MAX_IMPORT_SIZE = 20L * 1024 * 1024;
    private static final String XLSX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final byte[] PNG_SIGNATURE = new byte[] {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
    };
    private static final Set<String> SUPPORTED_TYPES = Set.of(
            QuoteService.DRAWING_BIZ_TYPE,
            HistoryImportService.IMPORT_BIZ_TYPE,
            HistoryDrawingService.DRAWING_BIZ_TYPE);

    private final QuoteTaskMapper quoteTaskMapper;
    private final HistoryPartMapper historyPartMapper;

    @Override
    public boolean supports(String bizType) {
        return SUPPORTED_TYPES.contains(bizType);
    }

    @Override
    public void check(MultipartFile file, String bizType, String bizId) {
        if (QuoteService.DRAWING_BIZ_TYPE.equals(bizType)) {
            StpUtil.checkPermission("estimation:quote:add");
            requireBizId(bizId, "测算任务ID不能为空");
            if (quoteTaskMapper.selectById(bizId) == null) throw new BizException("测算任务不存在");
            validate(file, MAX_DRAWING_SIZE, Set.of("pdf"));
            requireContentType(file, "application/pdf");
            requireHeader(file, "pdf");
            return;
        }
        StpUtil.checkPermission("estimation:history:manage");
        if (HistoryImportService.IMPORT_BIZ_TYPE.equals(bizType)) {
            if (bizId != null && !bizId.isBlank()) throw new BizException("历史导入文件不能指定业务ID");
            validate(file, MAX_IMPORT_SIZE, Set.of("xlsx"));
            requireContentType(file, XLSX_CONTENT_TYPE);
            requireHeader(file, "xlsx");
            return;
        }
        requireBizId(bizId, "历史零件ID不能为空");
        if (historyPartMapper.selectById(bizId) == null) throw new BizException("历史零件不存在");
        validate(file, MAX_DRAWING_SIZE, Set.of("pdf", "jpg", "jpeg", "png"));
        String ext = extension(file.getOriginalFilename());
        requireContentType(file, switch (ext) {
            case "pdf" -> "application/pdf";
            case "png" -> "image/png";
            default -> "image/jpeg";
        });
        requireHeader(file, ext);
    }

    private static void validate(MultipartFile file, long maxSize, Set<String> extensions) {
        if (file == null || file.isEmpty() || file.getSize() <= 0) throw new BizException("文件不能为空");
        if (file.getSize() > maxSize) {
            throw new BizException(maxSize == MAX_IMPORT_SIZE ? "Excel 文件不能超过20MB" : "图纸文件不能超过50MB");
        }
        if (!extensions.contains(extension(file.getOriginalFilename()))) throw new BizException("文件扩展名不受支持");
    }

    private static void requireContentType(MultipartFile file, String expected) {
        if (file.getContentType() == null || !expected.equalsIgnoreCase(file.getContentType())) {
            throw new BizException("文件MIME类型与扩展名不匹配");
        }
    }

    private static void requireHeader(MultipartFile file, String ext) {
        try (InputStream input = file.getInputStream()) {
            byte[] header = input.readNBytes(8);
            boolean valid = switch (ext) {
                case "pdf" -> header.length >= 5
                        && "%PDF-".equals(new String(header, 0, 5, StandardCharsets.US_ASCII));
                case "jpg", "jpeg" -> header.length >= 3
                        && header[0] == (byte) 0xff && header[1] == (byte) 0xd8
                        && header[2] == (byte) 0xff;
                case "png" -> Arrays.equals(header, PNG_SIGNATURE);
                case "xlsx" -> header.length >= 4 && header[0] == 0x50 && header[1] == 0x4b
                        && ((header[2] == 0x03 && header[3] == 0x04)
                                || (header[2] == 0x05 && header[3] == 0x06)
                                || (header[2] == 0x07 && header[3] == 0x08));
                default -> false;
            };
            if (!valid) throw new BizException("文件头与扩展名不匹配");
        } catch (Exception exception) {
            throw exception instanceof BizException bizException
                    ? bizException : new BizException("读取上传文件失败");
        }
    }

    private static String extension(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        return dot < 0 || dot == filename.length() - 1
                ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static void requireBizId(String bizId, String message) {
        if (bizId == null || bizId.isBlank()) throw new BizException(message);
    }
}
