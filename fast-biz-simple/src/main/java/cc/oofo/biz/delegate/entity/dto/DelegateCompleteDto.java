package cc.oofo.biz.delegate.entity.dto;

import java.util.Date;
import java.util.List;

import lombok.Data;

/**
 * 委托单完检 DTO(批量完检:一单多器具明细)
 *
 * @author jlqj 重构
 */
@Data
public class DelegateCompleteDto {

    /** 完检明细列表 */
    private List<CompleteItem> items;

    /**
     * 单条完检明细
     */
    @Data
    public static class CompleteItem {

        /** 器具ID(→biz_meter,定位明细) */
        private String meterId;

        /** 计量确认结论(dict:verify_conclusion) */
        private String confmConclusion;

        /** 检校结论原文(自由文本,不转码) */
        private String caliRstText;

        /** 证书编号 */
        private String certiNo;

        /** 证书有效期 */
        private Date validDate;

        /** 检校完成日期(不传则取当前) */
        private Date caliCpltDate;

        /** 检定人 */
        private String tester;

        /** 核验人 */
        private String checker;

        /** 计量确认人 */
        private String confmMan;

    }

}
