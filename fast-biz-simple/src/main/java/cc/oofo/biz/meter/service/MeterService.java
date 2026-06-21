package cc.oofo.biz.meter.service;

import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.entity.dto.MeterSaveDto;
import cc.oofo.biz.meter.entity.query.MeterQuery;
import cc.oofo.framework.core.service.BaseService;
import cc.oofo.framework.exception.BizException;

/**
 * 器具台账 Service
 *
 * @author jlqj 重构
 */
@Service
@Transactional
public class MeterService extends BaseService<Meter> {

    public Page<Meter> page(MeterQuery query) {
        return page(query.getMPPage(), query.getQueryWrapper());
    }

    public Meter detail(String id) {
        Meter meter = getById(id);
        if (meter == null) {
            throw new BizException("器具不存在");
        }
        return meter;
    }

    public String add(MeterSaveDto dto) {
        Meter entity = new Meter();
        BeanUtils.copyProperties(dto, entity);
        if (entity.getTransStatus() == null) {
            entity.setTransStatus("pending_accept");
        }
        if (entity.getStrgFlag() == null) {
            entity.setStrgFlag("unconfirmed");
        }
        save(entity);
        return entity.getId();
    }

    public void update(MeterSaveDto dto) {
        if (getById(dto.getId()) == null) {
            throw new BizException("器具不存在");
        }
        Meter entity = new Meter();
        BeanUtils.copyProperties(dto, entity);
        updateById(entity);
    }

    public void del(String id) {
        if (getById(id) == null) {
            throw new BizException("器具不存在");
        }
        removeById(id);
    }

}
