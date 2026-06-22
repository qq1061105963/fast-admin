package cc.oofo.biz.apply.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;

import cc.oofo.biz.apply.entity.Apply;
import cc.oofo.framework.core.mapper.BaseMapper;

/**
 * 强检申请 Mapper
 *
 * @author jlqj 重构
 */
@Mapper
public interface ApplyMapper extends BaseMapper<Apply> {

    /** 当前用户所属机构(备案登记默认申请单位;跳过 F1) */
    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT org_id FROM sys_user WHERE id = #{userId}")
    String selectUserOrgId(@Param("userId") String userId);

    /** 某机构的最大备案单号(生成流水用;跳过 F1) */
    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT MAX(apply_no) FROM biz_apply WHERE apply_org_id = #{orgId} AND is_deleted = 0")
    String selectMaxApplyNo(@Param("orgId") String orgId);
}
