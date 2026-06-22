package cc.oofo.biz.org.mapper;

import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;

import cc.oofo.biz.org.entity.Org;
import cc.oofo.framework.core.mapper.BaseMapper;

/**
 * 机构 Mapper
 *
 * @author jlqj 重构
 */
@Mapper
public interface OrgMapper extends BaseMapper<Org> {

    /**
     * 系统内已审核通过的检定机构列表(供"计划送检机构"等选择)。
     * 参考性引用列表,不受数据权限限制(@InterceptorIgnore 跳过 F1),否则受限用户拉不到机构。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT id, name, org_code FROM biz_org "
            + "WHERE is_instit = 1 AND audit_status = 'approved' AND is_deleted = 0 "
            + "ORDER BY name")
    List<Org> selectInstitutions();

    /**
     * 按ID批量取机构 {id, name}(列表 join 名称展示用)。
     * 跳过 F1:被引用机构(如委托的检定机构)可能不在当前用户数据范围内,否则名称查不全。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select("<script>SELECT id, name FROM biz_org WHERE id IN "
            + "<foreach collection='ids' item='i' open='(' separator=',' close=')'>#{i}</foreach></script>")
    List<Org> selectNamesByIds(@Param("ids") Collection<String> ids);

    /**
     * 按指定列(org_code 信用代码 / name 单位名)统计重复行数(注册审核查重,全局唯一,跳过 F1)。
     * column 来自代码常量(非用户输入),无注入风险。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select("<script>SELECT COUNT(*) FROM biz_org WHERE is_deleted = 0 AND ${column} = #{value} "
            + "<if test='excludeId != null and excludeId != \"\"'>AND id &lt;&gt; #{excludeId}</if></script>")
    long countByField(@Param("column") String column, @Param("value") String value,
            @Param("excludeId") String excludeId);
}
