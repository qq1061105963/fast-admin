package cc.oofo.system.file.spi;

import java.util.Set;

import cc.oofo.system.file.entity.SysFile;

/**
 * 允许业务模块保护复用系统文件表保存的业务文件。
 */
public interface FileAccessPolicy {

    Set<String> protectedBizTypes();

    default boolean supports(String bizType) {
        return bizType != null && protectedBizTypes().contains(bizType);
    }

    void checkGenericDownload(SysFile file);
}
