package cc.oofo.biz.dept.entity.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 业务部门保存DTO
 *
 * @author jlqj 重构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DeptSaveDto {

    /** 主键ID(编辑时传入) */
    private String id;

    /** 上级部门ID */
    private String pid;

    /** 所属机构(→biz_org) */
    private String orgId;

    /** 部门名称 */
    private String name;

    /** 联系人 */
    private String contact;

    /** 联系电话 */
    private String phone;

    /** 辖区行政区域 */
    private String areaCode;

    /** 是否计量主管部门 */
    private Boolean isResponDept;

    /** 状态(启用/停用) */
    private Boolean status;

}
