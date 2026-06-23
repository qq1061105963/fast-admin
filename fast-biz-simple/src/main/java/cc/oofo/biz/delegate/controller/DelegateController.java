package cc.oofo.biz.delegate.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cc.oofo.biz.delegate.entity.Delegate;
import cc.oofo.biz.delegate.entity.DelegateItem;
import cc.oofo.biz.delegate.entity.dto.DelegateActionDto;
import cc.oofo.biz.delegate.entity.dto.DelegateCompleteDto;
import cc.oofo.biz.delegate.entity.dto.DelegateCreateDto;
import cc.oofo.biz.delegate.entity.dto.DelegateUpdateDto;
import cc.oofo.biz.delegate.entity.query.DelegateQuery;
import cc.oofo.biz.delegate.service.DelegateService;
import cc.oofo.biz.meter.entity.Meter;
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

    /** 新建委托单(使用单位;返回 {id}) */
    @PostMapping
    public Rs<Map<String, String>> create(@RequestBody DelegateCreateDto dto) {
        return Rs.ok(Map.of("id", delegateService.create(dto)));
    }

    /** 编辑委托单(仅新委托单) */
    @PutMapping
    public Rs<Void> update(@RequestBody DelegateUpdateDto dto) {
        delegateService.update(dto);
        return Rs.ok();
    }

    /** 克隆委托单(复制主表+明细生成新单;返回 {id}) */
    @PostMapping(path = "/{id}/clone")
    public Rs<Map<String, String>> clone(@PathVariable String id) {
        return Rs.ok(Map.of("id", delegateService.cloneDelegate(id)));
    }

    /** 移除委托单中的器具(仅新委托单;body.meterIds) */
    @PostMapping(path = "/{id}/remove-items")
    public Rs<Void> removeItems(@PathVariable String id, @RequestBody DelegateActionDto dto) {
        delegateService.removeItems(id, dto.getMeterIds());
        return Rs.ok();
    }

    /** 可委托器具筛选(逾期未检 overdue / 即将到期 expiring / 任意 any) */
    @GetMapping(path = "/selectable-meters")
    public Ps<Meter> selectableMeters(@RequestParam(required = false) String orgId,
            @RequestParam(defaultValue = "any") String mode,
            @RequestParam(required = false) Integer days,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long pageSize) {
        return Ps.ok(delegateService.selectableMeters(orgId, mode, days, page, pageSize));
    }

    /** 使用单位:发送委托单(created → sent) */
    @PostMapping(path = "/{id}/send")
    public Rs<Void> send(@PathVariable String id) {
        delegateService.send(id);
        return Rs.ok();
    }

    // ==================== B6 完检流程 ====================

    /** 受理(全部/选中明细) */
    @PostMapping(path = "/{id}/accept")
    public Rs<Void> accept(@PathVariable String id, @RequestBody(required = false) DelegateActionDto dto) {
        delegateService.accept(id, dto);
        return Rs.ok();
    }

    /** 退回(全部/选中明细,释放器具) */
    @PostMapping(path = "/{id}/refuse")
    public Rs<Void> refuse(@PathVariable String id, @RequestBody(required = false) DelegateActionDto dto) {
        delegateService.refuse(id, dto);
        return Rs.ok();
    }

    /** 收货核对(全部/选中明细) */
    @PostMapping(path = "/{id}/receive")
    public Rs<Void> receive(@PathVariable String id, @RequestBody(required = false) DelegateActionDto dto) {
        delegateService.receive(id, dto);
        return Rs.ok();
    }

    /** 派岗/外发(外部同步=E5 stub) */
    @PostMapping(path = "/{id}/assign")
    public Rs<Void> assign(@PathVariable String id) {
        delegateService.assign(id);
        return Rs.ok();
    }

    /** 完检(批量:写明细+反写器具+整单判定) */
    @PostMapping(path = "/{id}/complete")
    public Rs<Void> complete(@PathVariable String id, @RequestBody DelegateCompleteDto dto) {
        delegateService.complete(id, dto);
        return Rs.ok();
    }

}
