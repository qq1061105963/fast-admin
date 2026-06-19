package cc.oofo.biz.org.controller;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.org.entity.Org;
import cc.oofo.biz.org.entity.dto.OrgSaveDto;
import cc.oofo.biz.org.entity.query.OrgQuery;
import cc.oofo.biz.org.service.OrgService;
import cc.oofo.framework.web.response.Rs;
import lombok.RequiredArgsConstructor;

/**
 * 机构 Controller(样板模块:验证 老organization+t_org → biz_org 迁移数据的全链路)
 *
 * @author jlqj 重构
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/biz/org")
public class OrgController {

    private final OrgService orgService;

    /** 分页查询 */
    @GetMapping
    public Rs<Page<Org>> page(OrgQuery query) {
        return Rs.ok(orgService.page(query));
    }

    /** 列表(可按 pid 取子级,用于树) */
    @GetMapping(path = "/list")
    public Rs<List<Org>> list(OrgQuery query) {
        return Rs.ok(orgService.list(query));
    }

    @PostMapping
    public Rs<Void> add(@RequestBody OrgSaveDto dto) {
        orgService.add(dto);
        return Rs.ok();
    }

    @PutMapping
    public Rs<Void> update(@RequestBody OrgSaveDto dto) {
        orgService.update(dto);
        return Rs.ok();
    }

    @DeleteMapping(path = "/{id}")
    public Rs<Void> del(@PathVariable String id) {
        orgService.del(id);
        return Rs.ok();
    }

}
