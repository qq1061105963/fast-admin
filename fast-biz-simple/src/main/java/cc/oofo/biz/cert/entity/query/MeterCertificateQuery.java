package cc.oofo.biz.cert.entity.query;

import cc.oofo.biz.cert.entity.MeterCertificate;
import cc.oofo.framework.core.entity.BaseQuery;
import cc.oofo.framework.core.query.annotation.Operator;
import cc.oofo.framework.core.query.annotation.QueryField;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 器具证书查询
 *
 * @author jlqj 重构
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class MeterCertificateQuery extends BaseQuery<MeterCertificate> {

    @QueryField(operator = Operator.EQ, prop = "meter_id")
    private String meterId;

    @QueryField(operator = Operator.LIKE, prop = "file_name")
    private String fileName;

}
