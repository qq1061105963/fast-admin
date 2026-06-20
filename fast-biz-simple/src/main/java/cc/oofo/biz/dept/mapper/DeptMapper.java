package cc.oofo.biz.dept.mapper;

import org.apache.ibatis.annotations.Mapper;

import cc.oofo.biz.dept.entity.Dept;
import cc.oofo.framework.core.mapper.BaseMapper;

/**
 * 业务部门 Mapper
 *
 * @author jlqj 重构
 */
@Mapper
public interface DeptMapper extends BaseMapper<Dept> {
}
