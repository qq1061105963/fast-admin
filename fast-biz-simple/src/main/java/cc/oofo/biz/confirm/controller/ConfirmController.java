package cc.oofo.biz.confirm.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import cc.oofo.biz.confirm.entity.dto.ConfirmBatchDto;
import cc.oofo.biz.confirm.entity.dto.ConfirmDto;
import cc.oofo.biz.confirm.entity.query.ConfirmQuery;
import cc.oofo.biz.confirm.service.ConfirmService;
import cc.oofo.biz.delegate.entity.DelegateItem;
import cc.oofo.framework.web.response.Ps;
import cc.oofo.framework.web.response.Rs;
import lombok.RequiredArgsConstructor;

/**
 * 计量确认 Controller(使用单位侧):完检确认 + 确认记录。
 *
 * @author jlqj 重构
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/biz/confirm")
public class ConfirmController {

    private final ConfirmService confirmService;

    /** 完检确认-待确认列表(已完检未确认) */
    @GetMapping(path = "/pending")
    public Ps<DelegateItem> pending(ConfirmQuery query) {
        return Ps.ok(confirmService.pending(query));
    }

    /** 确认记录-已确认列表 */
    @GetMapping(path = "/records")
    public Ps<DelegateItem> records(ConfirmQuery query) {
        return Ps.ok(confirmService.records(query));
    }

    /** 执行计量确认(写明细 + 反写器具状态) */
    @PostMapping
    public Rs<Void> confirm(@RequestBody ConfirmDto dto) {
        confirmService.confirm(dto);
        return Rs.ok();
    }

    /** 批量计量确认(同一结论确认多条;返回 {total,success,skipped}) */
    @PostMapping(path = "/batch")
    public Rs<Map<String, Object>> batchConfirm(@RequestBody ConfirmBatchDto dto) {
        return Rs.ok(confirmService.batchConfirm(dto));
    }

}
