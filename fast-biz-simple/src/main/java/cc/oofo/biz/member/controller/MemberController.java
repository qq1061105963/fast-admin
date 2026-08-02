package cc.oofo.biz.member.controller;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cc.oofo.biz.member.entity.MemberQuery;
import cc.oofo.biz.member.entity.MemberDeptVo;
import cc.oofo.biz.member.entity.MemberRoleVo;
import cc.oofo.biz.member.entity.MemberSaveDto;
import cc.oofo.biz.member.entity.MemberVo;
import cc.oofo.biz.member.service.MemberService;
import cc.oofo.framework.web.response.Ps;
import cc.oofo.framework.web.response.Rs;
import lombok.RequiredArgsConstructor;

/** 本单位用户管理接口。 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/biz/member")
public class MemberController {

    private final MemberService memberService;

    @GetMapping
    public Ps<MemberVo> page(MemberQuery query) {
        return Ps.ok(memberService.page(query), memberService.count(query));
    }

    @GetMapping(path = "/roles")
    public Rs<List<MemberRoleVo>> roles() {
        return Rs.ok(memberService.assignableRoles());
    }

    @GetMapping(path = "/departments")
    public Rs<List<MemberDeptVo>> departments() {
        return Rs.ok(memberService.departments());
    }

    @PostMapping
    public Rs<Void> add(@RequestBody MemberSaveDto dto) {
        memberService.add(dto);
        return Rs.ok();
    }

    @PutMapping
    public Rs<Void> update(@RequestBody MemberSaveDto dto) {
        memberService.update(dto);
        return Rs.ok();
    }

    @DeleteMapping(path = "/{id}")
    public Rs<Void> delete(@PathVariable String id) {
        memberService.delete(id);
        return Rs.ok();
    }
}
