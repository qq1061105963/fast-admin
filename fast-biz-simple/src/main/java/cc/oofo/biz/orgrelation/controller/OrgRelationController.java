package cc.oofo.biz.orgrelation.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cc.oofo.biz.orgrelation.entity.dto.OrgRelationDto;
import cc.oofo.biz.orgrelation.entity.vo.OrgRelationVo;
import cc.oofo.biz.orgrelation.service.OrgRelationService;
import cc.oofo.framework.web.response.Rs;
import lombok.RequiredArgsConstructor;

/**
 * 机构审批关系 Controller(我的审批单位/检定机构管理,由老 /orgRelation 迁移)。
 *
 * <p>applyOrgId 取当前登录用户机构,各接口仅作用于本机构。
 *
 * @author jlqj 重构
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/biz/org-relation")
public class OrgRelationController {

    private final OrgRelationService orgRelationService;

    /** 我的审批/监管单位列表(relType 可选 instit/govern;orgName 模糊) */
    @GetMapping
    public Rs<List<OrgRelationVo>> list(@RequestParam(required = false) String relType,
            @RequestParam(required = false) String orgName) {
        return Rs.ok(orgRelationService.myRelations(relType, orgName));
    }

    /** 可添加的机构(检定/监管 + 已审核 + 未绑定) */
    @GetMapping(path = "/selectable")
    public Rs<List<Map<String, Object>>> selectable(@RequestParam(required = false) String orgName) {
        return Rs.ok(orgRelationService.selectable(orgName));
    }

    /** 批量绑定审批单位(body.institIds + body.relType) */
    @PostMapping
    public Rs<Void> add(@RequestBody OrgRelationDto dto) {
        orgRelationService.batchAdd(dto.getInstitIds(), dto.getRelType());
        return Rs.ok();
    }

    /** 批量解绑(body.ids) */
    @DeleteMapping
    public Rs<Void> del(@RequestBody OrgRelationDto dto) {
        orgRelationService.batchDelete(dto.getIds());
        return Rs.ok();
    }
}
