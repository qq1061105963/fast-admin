package cc.oofo.biz.org.entity.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 机构保存DTO
 *
 * @author jlqj 重构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OrgSaveDto {

    /** 主键ID(编辑时传入) */
    private String id;

    /** 上级机构ID */
    private String pid;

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

    /** 单位简介 */
    private String introduction;

}
