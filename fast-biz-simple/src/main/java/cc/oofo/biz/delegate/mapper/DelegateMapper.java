package cc.oofo.biz.delegate.mapper;

import org.apache.ibatis.annotations.Mapper;

import cc.oofo.biz.delegate.entity.Delegate;
import cc.oofo.framework.core.mapper.BaseMapper;

/**
 * 检定委托 Mapper
 *
 * @author jlqj 重构
 */
@Mapper
public interface DelegateMapper extends BaseMapper<Delegate> {
}
