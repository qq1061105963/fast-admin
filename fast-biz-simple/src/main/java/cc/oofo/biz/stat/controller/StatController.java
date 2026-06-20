package cc.oofo.biz.stat.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cc.oofo.biz.stat.entity.dto.StatOverviewDto;
import cc.oofo.biz.stat.service.StatService;
import cc.oofo.framework.web.response.Rs;
import lombok.RequiredArgsConstructor;

/**
 * 统计 Controller(首页 dashboard 概览)
 *
 * @author jlqj 重构
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/biz/stat")
public class StatController {

    private final StatService statService;

    /** 首页概览:机构/器具/委托/申请/证书 关键计数 */
    @GetMapping(path = "/overview")
    public Rs<StatOverviewDto> overview() {
        return Rs.ok(statService.overview());
    }

}
