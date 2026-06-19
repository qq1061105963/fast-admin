package cc.oofo.biz.cert.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 器具检定证书(由老 t_meter_certificate 迁移;一器具多证书)
 *
 * @author jlqj 重构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("biz_meter_certificate")
public class MeterCertificate extends BaseEntity<MeterCertificate> {

    /** 器具(→biz_meter) */
    private String meterId;

    /** 证书文件名 */
    private String fileName;

    /** 证书文件地址(老相对路径;物理文件搬运后改挂 sys_file) */
    private String certificateUrl;

    /** 关联 sys_file.id(新上传走 sys_file;老数据为空,靠 certificateUrl) */
    private String fileId;

}
