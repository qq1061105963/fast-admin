package cc.oofo.biz.delegate.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.delegate.entity.Delegate;
import cc.oofo.biz.delegate.entity.DelegateItem;
import cc.oofo.biz.delegate.entity.query.DelegateQuery;
import cc.oofo.biz.delegate.mapper.DelegateItemMapper;
import cc.oofo.framework.core.service.BaseService;
import cc.oofo.framework.exception.BizException;
import lombok.RequiredArgsConstructor;

/**
 * 检定委托 Service
 *
 * @author jlqj 重构
 */
@Service
@Transactional
@RequiredArgsConstructor
public class DelegateService extends BaseService<Delegate> {

    private final DelegateItemMapper delegateItemMapper;

    public Page<Delegate> page(DelegateQuery query) {
        return page(query.getMPPage(), query.getQueryWrapper());
    }

    public Delegate detail(String id) {
        Delegate entity = getById(id);
        if (entity == null) {
            throw new BizException("委托单不存在");
        }
        return entity;
    }

    /** 按委托单查明细(器具明细列表) */
    public List<DelegateItem> items(String delegateId) {
        return delegateItemMapper.selectList(
                new QueryWrapper<DelegateItem>().eq("delegate_id", delegateId));
    }

    public void del(String id) {
        if (getById(id) == null) {
            throw new BizException("委托单不存在");
        }
        removeById(id);
    }

}
