package cc.oofo.biz.apply.mapper;

import org.apache.ibatis.annotations.Mapper;

import cc.oofo.biz.apply.entity.Apply;
import cc.oofo.framework.core.mapper.BaseMapper;

/**
 * 强检申请 Mapper
 *
 * @author jlqj 重构
 */
@Mapper
public interface ApplyMapper extends BaseMapper<Apply> {
}
