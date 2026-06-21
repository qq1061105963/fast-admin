package cc.oofo.biz.meter.entity.vo;

import cc.oofo.framework.excel.Excel;
import lombok.Data;

/**
 * 器具台账导出 VO(展示值已在 Service 预解析为中文/A-B-C,列对齐器具查询)
 *
 * @author jlqj 重构
 */
@Data
public class MeterExportVo {

    @Excel(name = "自编号", sort = 1, width = 18)
    private String devCode;

    @Excel(name = "器具名称", sort = 2, width = 24)
    private String name;

    @Excel(name = "规格型号", sort = 3, width = 18)
    private String model;

    @Excel(name = "测量范围", sort = 4, width = 18)
    private String meaRange;

    @Excel(name = "准确度", sort = 5, width = 14)
    private String accuracy;

    @Excel(name = "项别", sort = 6, width = 16)
    private String categoryName;

    @Excel(name = "种别", sort = 7, width = 20)
    private String className;

    @Excel(name = "ABC", sort = 8, width = 8)
    private String abc;

    @Excel(name = "用途", sort = 9, width = 12)
    private String usage;

    @Excel(name = "强检判定", sort = 10, width = 12)
    private String strg;

    @Excel(name = "流转状态", sort = 11, width = 12)
    private String status;

    @Excel(name = "制造厂商", sort = 12, width = 24)
    private String facName;

    @Excel(name = "出厂编号", sort = 13, width = 18)
    private String facCode;

    @Excel(name = "证书编号", sort = 14, width = 18)
    private String certiNo;

    @Excel(name = "有效期", sort = 15, width = 14)
    private String validDate;
}
