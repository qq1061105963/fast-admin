package cc.oofo.system.file.entity.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import cc.oofo.system.file.entity.SysFile;
import lombok.Builder;
import lombok.Data;

/**
 * 系统文件上传安全响应。
 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SysFileUploadDto {

    private String id;
    private String url;

    public static SysFileUploadDto from(SysFile file, boolean includeUrl) {
        return SysFileUploadDto.builder()
                .id(file.getId())
                .url(includeUrl ? file.getUrl() : null)
                .build();
    }
}
