package cc.oofo.biz.meter.entity.vo;

import java.util.Date;

import lombok.Data;

/**
 * 器具打印 VO(证书/标签打印所需字段;前端渲染打印)
 *
 * @author jlqj 重构
 */
@Data
public class MeterPrintVo {

    /** 器具唯一码(可生成二维码) */
    private String metCode;

    /** 自编号 */
    private String devCode;

    /** 器具名称 */
    private String name;

    /** 规格型号 */
    private String model;

    /** 测量范围 */
    private String meaRange;

    /** 准确度 */
    private String accuracy;

    /** 制造厂商 */
    private String facName;

    /** 证书编号 */
    private String certiNo;

    /** 检定结论(dict:verify_conclusion,前端解析) */
    private String confmConclusion;

    /** 证书有效期 */
    private Date validDate;

}
