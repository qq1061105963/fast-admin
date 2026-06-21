package cc.oofo.biz.stat.entity.vo;

import cc.oofo.framework.excel.Excel;
import lombok.Data;

/**
 * 检定台账导出 VO(展示值已在 Service 预解析为中文)。
 * 对齐老「强制检定工作计量器具台账」导出列。
 *
 * @author jlqj 重构
 */
@Data
public class VerificationLedgerExportVo {

    @Excel(name = "委托单号", sort = 1, width = 20)
    private String orderNo;

    @Excel(name = "使用单位", sort = 2, width = 30)
    private String orgName;

    @Excel(name = "器具名称", sort = 3, width = 24)
    private String meterName;

    @Excel(name = "规格型号", sort = 4, width = 18)
    private String model;

    @Excel(name = "测量范围", sort = 5, width = 18)
    private String meaRange;

    @Excel(name = "准确度", sort = 6, width = 14)
    private String accuracy;

    @Excel(name = "自编号", sort = 7, width = 18)
    private String devCode;

    @Excel(name = "出厂编号", sort = 8, width = 18)
    private String facCode;

    @Excel(name = "专业", sort = 9, width = 14)
    private String profName;

    @Excel(name = "用途", sort = 10, width = 14)
    private String usageName;

    @Excel(name = "检定机构", sort = 11, width = 30)
    private String veriOrgName;

    @Excel(name = "证书编号", sort = 12, width = 18)
    private String certiNo;

    @Excel(name = "检定结论", sort = 13, width = 12)
    private String confmLabel;

    @Excel(name = "状态", sort = 14, width = 12)
    private String statusLabel;

    @Excel(name = "检定日期", sort = 15, width = 14)
    private String caliCpltDate;

    @Excel(name = "有效期", sort = 16, width = 14)
    private String validDate;
}
