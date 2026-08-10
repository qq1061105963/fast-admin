package cc.oofo.system.file.entity.dto;

import java.sql.Timestamp;

import cc.oofo.system.file.entity.SysFile;
import lombok.Builder;
import lombok.Data;

/**
 * 系统文件列表安全投影。
 */
@Data
@Builder
public class SysFileListDto {

    private String id;
    private String originalName;
    private Long size;
    private String contentType;
    private String ext;
    private String hash;
    private String storageType;
    private String bizType;
    private String createdBy;
    private Timestamp createdAt;

    public static SysFileListDto from(SysFile file) {
        return SysFileListDto.builder()
                .id(file.getId())
                .originalName(file.getOriginalName())
                .size(file.getSize())
                .contentType(file.getContentType())
                .ext(file.getExt())
                .hash(file.getHash())
                .storageType(file.getStorageType())
                .bizType(file.getBizType())
                .createdBy(file.getCreatedBy())
                .createdAt(file.getCreatedAt())
                .build();
    }
}
