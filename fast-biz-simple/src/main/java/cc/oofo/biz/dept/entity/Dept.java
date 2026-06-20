package cc.oofo.biz.dept.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 业务部门(由老 department 迁移而来,平行 biz_org 的机构内部部门树)
 *
 * @author jlqj 重构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@TableName("biz_dept")
public class Dept extends BaseEntity<Dept> {

    /** 上级部门ID,顶级为 null */
    private String pid;

    /** 祖级路径(id 逗号链) */
    private String ancestors;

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
