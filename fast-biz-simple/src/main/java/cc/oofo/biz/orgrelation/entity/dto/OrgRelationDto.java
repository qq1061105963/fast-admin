package cc.oofo.biz.orgrelation.entity.dto;

import java.util.List;

import lombok.Data;

/**
 * 机构审批关系 批量操作 DTO(添加/删除双用)。
 *
 * @author jlqj 重构
 */
@Data
public class OrgRelationDto {

    /** 添加用:要绑定的机构ID列表 */
    private List<String> institIds;

    /** 添加用:关系类型(instit/govern/both),空=instit */
    private String relType;

    /** 删除用:要解绑的关系ID列表 */
    private List<String> ids;
}
