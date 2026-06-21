package cc.oofo.biz.meter.mapper;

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
}
