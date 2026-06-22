package cc.oofo.biz.meter.mapper;

import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;

import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.framework.core.mapper.BaseMapper;

/**
 * 器具台账 Mapper
 *
 * @author jlqj 重构
 */
@Mapper
public interface MeterMapper extends BaseMapper<Meter> {

    /**
     * 取指定用户所属机构ID(器具导入时默认归属当前登录用户机构)。
     *
     * <p>{@code @InterceptorIgnore} 跳过 F1 数据权限注入:MeterMapper 已登记 org_id 列,
     * 否则拦截器会对此 sys_user 查询误注入机构过滤。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT org_id FROM sys_user WHERE id = #{userId}")
    String selectUserOrgId(@Param("userId") String userId);

    /**
     * 按ID批量取器具 {id, name, model, fac_code}(委托/备案明细 join 器具名展示用)。
     *
     * <p>{@code @InterceptorIgnore} 跳过 F1:审核场景下检定机构需看使用单位器具,
     * 被引用器具可能不在当前用户数据范围内,否则名称查不全。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select("<script>SELECT id, name, model, fac_code FROM biz_meter WHERE id IN "
            + "<foreach collection='ids' item='i' open='(' separator=',' close=')'>#{i}</foreach></script>")
    List<Meter> selectInfoByIds(@Param("ids") Collection<String> ids);
}
