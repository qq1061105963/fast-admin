package cc.oofo.biz.dept.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;

import cc.oofo.biz.dept.entity.Dept;
import cc.oofo.framework.core.mapper.BaseMapper;

/**
 * 业务部门 Mapper
 *
 * @author jlqj 重构
 */
@Mapper
public interface DeptMapper extends BaseMapper<Dept> {

    /**
     * 按机构取部门 {id, name}(委托新增"检定单位部门"下拉)。
     * {@code @InterceptorIgnore} 跳过 F1:使用单位需选检定机构的部门,该部门不在自身数据范围内。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT id, name FROM biz_dept WHERE org_id = #{orgId} AND is_deleted = 0 ORDER BY name")
    List<Dept> selectByOrg(@Param("orgId") String orgId);
}
