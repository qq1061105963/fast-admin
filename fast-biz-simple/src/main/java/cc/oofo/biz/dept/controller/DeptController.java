package cc.oofo.biz.dept.controller;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cc.oofo.biz.dept.entity.Dept;
import cc.oofo.biz.dept.entity.dto.DeptSaveDto;
import cc.oofo.biz.dept.entity.query.DeptQuery;
import cc.oofo.biz.dept.service.DeptService;
import cc.oofo.framework.web.response.Ps;
import cc.oofo.framework.web.response.Rs;
import lombok.RequiredArgsConstructor;

/**
 * 业务部门 Controller(由老 department 迁移而来)
 *
 * @author jlqj 重构
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/biz/dept")
public class DeptController {

    private final DeptService deptService;

    /** 分页查询(返回 {items,total}) */
    @GetMapping
    public Ps<Dept> page(DeptQuery query) {
        return Ps.ok(deptService.page(query));
    }

    /** 列表(可按 orgId/pid 取,用于树/下拉) */
    @GetMapping(path = "/list")
    public Rs<List<Dept>> list(DeptQuery query) {
        return Rs.ok(deptService.list(query));
    }

    /** 按机构取部门(委托新增"检定单位部门"下拉;绕 F1) */
    @GetMapping(path = "/by-org")
    public Rs<List<Dept>> byOrg(@org.springframework.web.bind.annotation.RequestParam String orgId) {
        return Rs.ok(deptService.byOrg(orgId));
    }

    @PostMapping
    public Rs<Void> add(@RequestBody DeptSaveDto dto) {
        deptService.add(dto);
        return Rs.ok();
    }

    @PutMapping
    public Rs<Void> update(@RequestBody DeptSaveDto dto) {
        deptService.update(dto);
        return Rs.ok();
    }

    @DeleteMapping(path = "/{id}")
    public Rs<Void> del(@PathVariable String id) {
        deptService.del(id);
        return Rs.ok();
    }

}
