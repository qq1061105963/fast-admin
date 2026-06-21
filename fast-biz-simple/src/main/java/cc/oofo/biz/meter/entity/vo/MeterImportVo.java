package cc.oofo.biz.meter.entity.vo;

import cc.oofo.framework.excel.Excel;
import lombok.Data;

/**
 * 器具台账导入 VO(批量录入;字典码字段 v1 暂不导入,后续加反查)
 *
 * @author jlqj 重构
 */
@Data
public class MeterImportVo {

    @Excel(name = "器具名称", sort = 1, width = 24, required = true, sample = "压力表")
    private String name;

    @Excel(name = "规格型号", sort = 2, width = 18, sample = "Y-100")
    private String model;

    @Excel(name = "自编号", sort = 3, width = 18, sample = "ZJS-001")
    private String devCode;

    @Excel(name = "出厂编号", sort = 4, width = 18)
    private String facCode;

    @Excel(name = "制造厂商", sort = 5, width = 24)
    private String facName;

    @Excel(name = "测量范围", sort = 6, width = 18)
    private String meaRange;

    @Excel(name = "准确度", sort = 7, width = 14)
    private String accuracy;

    /** 项别(中文,导入时反查为 category_code) */
    @Excel(name = "项别", sort = 8, width = 16, sample = "压力")
    private String categoryName;

    /** 种别(中文,导入时反查为 class_code) */
    @Excel(name = "种别", sort = 9, width = 20)
    private String className;

    /** 流转状态(中文,导入时反查为 trans_status;空则默认在用) */
    @Excel(name = "流转状态", sort = 10, width = 12, sample = "在用")
    private String statusName;

}
