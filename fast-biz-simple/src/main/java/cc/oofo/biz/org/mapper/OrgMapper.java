package cc.oofo.biz.org.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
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
}
