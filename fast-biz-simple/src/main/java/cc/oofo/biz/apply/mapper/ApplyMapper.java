package cc.oofo.biz.apply.mapper;

import java.util.Collection;
import java.util.List;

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

    /**
     * 统计给定器具中"满足自动审批条件"的数量:
     * 强检目录(is_compulsory_meter=1) + 证书在有效期内(valid_date>now) + 已有检定完成明细(completed)。
     * 供自动审批判定整单是否全部满足。跳过 F1(定时任务无上下文)。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select("<script>"
            + "SELECT COUNT(DISTINCT m.id) FROM biz_meter m "
            + "WHERE m.is_deleted = 0 AND m.is_compulsory_meter = 1 "
            + "AND m.valid_date IS NOT NULL AND m.valid_date > NOW() "
            + "AND m.id IN <foreach collection='meterIds' item='mid' open='(' separator=',' close=')'>#{mid}</foreach> "
            + "AND EXISTS (SELECT 1 FROM biz_delegate_item di "
            + "  WHERE di.meter_id = m.id AND di.is_deleted = 0 AND di.detail_status = 'completed')"
            + "</script>")
    long countAutoAuditEligible(@Param("meterIds") Collection<String> meterIds);

    /**
     * 给定器具中,已在"待审(pending)备案单"内的器具id(用于重复备案校验:
     * 同一器具不可同时在多个待审备案单)。跳过 F1。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select("<script>"
            + "SELECT DISTINCT ai.meter_id FROM biz_apply_item ai "
            + "JOIN biz_apply a ON a.id = ai.apply_id "
            + "WHERE a.is_deleted = 0 AND ai.is_deleted = 0 AND a.audit_status = 'pending' "
            + "AND ai.meter_id IN <foreach collection='meterIds' item='mid' open='(' separator=',' close=')'>#{mid}</foreach>"
            + "</script>")
    List<String> selectPendingMeterIds(@Param("meterIds") Collection<String> meterIds);
}
