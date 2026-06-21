package cc.oofo.biz.stat.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.metadata.IPage;

import cc.oofo.biz.stat.entity.dto.StatOverviewDto;
import cc.oofo.biz.stat.entity.dto.VerificationLedgerRow;
import cc.oofo.biz.stat.entity.dto.VerificationReportRow;
import cc.oofo.biz.stat.entity.vo.VerificationLedgerExportVo;
import cc.oofo.biz.stat.service.StatService;
import cc.oofo.framework.excel.ExcelUtil;
import cc.oofo.framework.web.response.Ps;
import cc.oofo.framework.web.response.Rs;
import jakarta.servlet.http.HttpServletResponse;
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

    /**
     * 检定情况汇总报表(按 辖区 district / 单位 organization / 器具名称 meter_name 维度聚合)。
     * 自动按当前用户数据范围过滤。
     */
    @GetMapping(path = "/verification-report")
    public Rs<List<VerificationReportRow>> verificationReport(
            @RequestParam(defaultValue = "district") String dimension,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return Rs.ok(statService.verificationReport(dimension, startDate, endDate));
    }

    /**
     * 检定台账分页(对应老 statistic.countMeters):强检器具检定明细。
     * 按当前用户数据范围自动过滤。
     *
     * @param type 明细状态 returned/accepted/completed,空=全部
     */
    @GetMapping(path = "/ledger")
    public Ps<VerificationLedgerRow> ledger(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String profCode,
            @RequestParam(required = false) String usageCode,
            @RequestParam(required = false) String area,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long pageSize) {
        IPage<VerificationLedgerRow> p =
                statService.ledgerPage(type, profCode, usageCode, area, startDate, endDate, page, pageSize);
        return Ps.ok(p);
    }

    /** 检定台账导出 Excel(同筛选 + F1 范围) */
    @GetMapping(path = "/ledger/export")
    public void ledgerExport(HttpServletResponse response,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String profCode,
            @RequestParam(required = false) String usageCode,
            @RequestParam(required = false) String area,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        ExcelUtil.export(response, "检定台账", VerificationLedgerExportVo.class,
                statService.ledgerExport(type, profCode, usageCode, area, startDate, endDate));
    }

}
