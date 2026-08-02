package cc.oofo.biz.org.entity;

import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 机构(由老 organization + t_org 合并迁移而来)
 *
 * @author jlqj 重构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("biz_org")
public class Org extends BaseEntity<Org> {

    /** 上级机构ID(KSUID),顶级为 null */
    private String pid;

    /** 祖级路径(id 逗号链) */
    private String ancestors;

    /** 统一社会信用代码/单位代码 */
    private String orgCode;

    /** 单位名称 */
    private String name;

    /** 简称 */
    private String abbr;

    /** 拼音码 */
    private String symbol;

    /** 所属行业(dict:industry_type) */
    private String industryType;

    /** 行政区域 */
    private String areaCode;

    /** 管辖区域 */
    private String jurisCode;

    /** 联系地址 */
    private String address;

    /** 法人代表 */
    private String legalRepre;

    /** 联系人 */
    private String contact;

    /** 联系电话 */
    private String contactPhone;

    /** 单位邮箱 */
    private String orgEmail;

    /** 收款单位(检定机构收费信息) */
    private String payeeOrg;

    /** 开户银行 */
    private String bankName;

    /** 银行账号 */
    private String bankAccount;

    /** 经度 */
    private BigDecimal longitude;

    /** 纬度 */
    private BigDecimal latitude;

    /** 是否检定校准机构 */
    private Boolean isInstit;

    /** 是否制造/销售企业 */
    private Boolean isEnterp;

    /** 是否政府管理单位 */
    private Boolean isGovern;

    /** 是否民生计量 */
    private Boolean isPeoplive;

    /** 是否一般使用单位 */
    private Boolean isGeneral;

    /** 单位状态(dict:org_audit_status) */
    private String auditStatus;

    /** 审核日期 */
    private Date auditDate;

    /** 审核人 */
    private String auditPerson;

    /** 数据来源 */
    private String whereFrom;

    /** 单位简介 */
    private String introduction;

    /** 上级机构名称(列表展示,非持久;C7 page 后 enrich) */
    @TableField(exist = false)
    private String pidName;

    /** 当前登录人是否可维护该机构(用于辖区列表按行隐藏编辑操作) */
    @TableField(exist = false)
    private Boolean manageable;

}
