package cc.oofo.biz.orgrelation.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;

import cc.oofo.biz.orgrelation.entity.OrgRelation;
import cc.oofo.biz.orgrelation.entity.vo.OrgRelationVo;
import cc.oofo.framework.core.mapper.BaseMapper;

/**
 * 机构审批关系 Mapper
 *
 * @author jlqj 重构
 */
@Mapper
public interface OrgRelationMapper extends BaseMapper<OrgRelation> {

    /** 我的审批/监管单位(join biz_org 取机构信息) */
    List<OrgRelationVo> selectMyRelations(@Param("applyOrgId") String applyOrgId,
            @Param("relType") String relType, @Param("orgName") String orgName);

    /** 可添加机构(检定/监管机构 + 已审核 + 未绑定) */
    List<Map<String, Object>> selectSelectable(@Param("applyOrgId") String applyOrgId,
            @Param("orgName") String orgName);

    /** 当前用户机构(跳过 F1) */
    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT org_id FROM sys_user WHERE id = #{userId}")
    String selectUserOrgId(@Param("userId") String userId);
}
