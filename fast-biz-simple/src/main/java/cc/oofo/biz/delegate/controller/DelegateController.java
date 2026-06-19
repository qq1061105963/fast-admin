package cc.oofo.biz.delegate.controller;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cc.oofo.biz.delegate.entity.Delegate;
import cc.oofo.biz.delegate.entity.DelegateItem;
import cc.oofo.biz.delegate.entity.query.DelegateQuery;
import cc.oofo.biz.delegate.service.DelegateService;
import cc.oofo.framework.web.response.Ps;
import cc.oofo.framework.web.response.Rs;
import lombok.RequiredArgsConstructor;

/**
 * 检定委托 Controller(由老 t_jdelegatemaster/t_delegatemaster 合并迁移)
 *
 * @author jlqj 重构
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/biz/delegate")
public class DelegateController {

    private final DelegateService delegateService;

    /** 分页查询(返回 {items,total}) */
    @GetMapping
    public Ps<Delegate> page(DelegateQuery query) {
        return Ps.ok(delegateService.page(query));
    }

    /** 委托单详情 */
    @GetMapping(path = "/{id}")
    public Rs<Delegate> detail(@PathVariable String id) {
        return Rs.ok(delegateService.detail(id));
    }

    /** 委托单的器具明细 */
    @GetMapping(path = "/{id}/items")
    public Rs<List<DelegateItem>> items(@PathVariable String id) {
        return Rs.ok(delegateService.items(id));
    }

    @DeleteMapping(path = "/{id}")
    public Rs<Void> del(@PathVariable String id) {
        delegateService.del(id);
        return Rs.ok();
    }

}
