package cc.oofo.biz.org.entity.dto;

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

    /** 所属行业(dict:industry_type) */
    private String industryType;

    /** 行政区域 */
    private String areaCode;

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

    /** 单位状态(dict:org_audit_status) */
    private String auditStatus;

    /** 单位简介 */
    private String introduction;

}
