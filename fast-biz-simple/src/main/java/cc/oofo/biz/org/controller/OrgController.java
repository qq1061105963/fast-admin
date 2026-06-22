package cc.oofo.biz.org.controller;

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

import cc.oofo.biz.org.entity.Org;
import cc.oofo.biz.org.entity.dto.OrgAuditDto;
import cc.oofo.biz.org.entity.dto.OrgSaveDto;
import cc.oofo.biz.org.entity.query.OrgQuery;
import cc.oofo.biz.org.service.OrgService;
import cc.oofo.framework.web.response.Ps;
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

    /** 分页查询(返回 {items,total},对接 vxe-table) */
    @GetMapping
    public Ps<Org> page(OrgQuery query) {
        return Ps.ok(orgService.page(query));
    }

    /** 列表(可按 pid 取子级,用于树) */
    @GetMapping(path = "/list")
    public Rs<List<Org>> list(OrgQuery query) {
        return Rs.ok(orgService.list(query));
    }

    /** 已审核通过的检定机构(供"计划送检机构"选择,不受数据权限限制) */
    @GetMapping(path = "/institutions")
    public Rs<List<Org>> institutions() {
        return Rs.ok(orgService.institutions());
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

    /**
     * 注册审核(单步:通过/驳回)。待审列表用 page?auditStatus=pending 查询。
     * 老编码中心备案/检道回执属外部对接,随 E5 后补。
     */
    @PostMapping(path = "/audit")
    public Rs<Void> audit(@RequestBody OrgAuditDto dto) {
        orgService.audit(dto);
        return Rs.ok();
    }

    /**
     * 唯一性校验(注册/编辑企业实时查重,对照老 checkorgcode/checkorgname)。
     * field=orgCode(信用代码)/name(单位名);返回 {unique:true/false}。
     */
    @GetMapping(path = "/check-unique")
    public Rs<Map<String, Boolean>> checkUnique(@RequestParam String field,
            @RequestParam String value, @RequestParam(required = false) String excludeId) {
        return Rs.ok(Map.of("unique", orgService.isUnique(field, value, excludeId)));
    }

}
