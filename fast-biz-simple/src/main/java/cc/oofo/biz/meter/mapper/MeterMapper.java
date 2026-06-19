package cc.oofo.biz.meter.mapper;

import org.apache.ibatis.annotations.Mapper;

import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.framework.core.mapper.BaseMapper;

/**
 * 器具台账 Mapper
 *
 * @author jlqj 重构
 */
@Mapper
public interface MeterMapper extends BaseMapper<Meter> {
}
