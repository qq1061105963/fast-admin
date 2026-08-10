package cc.oofo.system.file.spi;

import org.springframework.web.multipart.MultipartFile;

/**
 * 允许业务模块在复用系统上传端点时限定自己的权限和文件范围。
 */
public interface FileUploadPolicy {

    boolean supports(String bizType);

    void check(MultipartFile file, String bizType, String bizId);
}
