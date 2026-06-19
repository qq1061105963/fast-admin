package cc.oofo.biz.cert.entity.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.Data;

/**
 * 器具证书保存DTO(前端先上传 sys_file 拿 fileId,再创建本记录)
 *
 * @author jlqj 重构
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MeterCertificateSaveDto {

    /** 器具ID(→biz_meter) */
    private String meterId;

    /** 证书文件名 */
    private String fileName;

    /** sys_file.id(由 /system/file/upload 返回) */
    private String fileId;

    /** 证书文件地址(sys_file.url,便于直接展示) */
    private String certificateUrl;

}
