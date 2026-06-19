package cc.oofo.biz.apply.controller;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cc.oofo.biz.apply.entity.Apply;
import cc.oofo.biz.apply.entity.ApplyItem;
import cc.oofo.biz.apply.entity.dto.ApplyAuditDto;
import cc.oofo.biz.apply.entity.dto.ApplyConfirmDto;
import cc.oofo.biz.apply.entity.query.ApplyQuery;
import cc.oofo.biz.apply.service.ApplyService;
import cc.oofo.framework.web.response.Ps;
import cc.oofo.framework.web.response.Rs;
import lombok.RequiredArgsConstructor;

/**
 * 强检申请 Controller(由老 t_apply/t_applies 迁移;只读列表+详情+明细,创建/审核=B4 延后)
 *
 * @author jlqj 重构
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/biz/apply")
public class ApplyController {

    private final ApplyService applyService;

    /** 分页查询(返回 {items,total}) */
    @GetMapping
    public Ps<Apply> page(ApplyQuery query) {
        return Ps.ok(applyService.page(query));
    }

    /** 申请单详情 */
    @GetMapping(path = "/{id}")
    public Rs<Apply> detail(@PathVariable String id) {
        return Rs.ok(applyService.detail(id));
    }

    /** 申请单的器具明细 */
    @GetMapping(path = "/{id}/items")
    public Rs<List<ApplyItem>> items(@PathVariable String id) {
        return Rs.ok(applyService.items(id));
    }

    @DeleteMapping(path = "/{id}")
    public Rs<Void> del(@PathVariable String id) {
        applyService.del(id);
        return Rs.ok();
    }

    /** 单步审核(通过/驳回) */
    @PostMapping(path = "/audit")
    public Rs<Void> audit(@RequestBody ApplyAuditDto dto) {
        applyService.audit(dto);
        return Rs.ok();
    }

    /** 对明细确认强检/非强检 */
    @PostMapping(path = "/confirm-strg")
    public Rs<Void> confirmStrg(@RequestBody ApplyConfirmDto dto) {
        applyService.confirmStrg(dto);
        return Rs.ok();
    }

}
