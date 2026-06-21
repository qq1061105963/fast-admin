package cc.oofo.biz.confirm.service;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.confirm.entity.dto.ConfirmBatchDto;
import cc.oofo.biz.confirm.entity.dto.ConfirmDto;
import cc.oofo.biz.confirm.entity.query.ConfirmQuery;
import cc.oofo.biz.delegate.entity.DelegateItem;
import cc.oofo.biz.delegate.mapper.DelegateItemMapper;
import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.mapper.MeterMapper;
import cc.oofo.framework.exception.BizException;
import lombok.RequiredArgsConstructor;

/**
 * 计量确认 Service(使用单位侧):完检确认待确认 / 确认记录 / 执行确认。
 * 执行确认 = 写明细(结论/有效期/证书号/确认人)+ 反写器具(结论/有效期/证书号;不合格→停用,否则在用)。
 *
 * @author jlqj 重构
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ConfirmService {

    private final DelegateItemMapper delegateItemMapper;
    private final MeterMapper meterMapper;

    /** 完检确认-待确认:已完检(detail_status=completed)且尚无计量确认结论 */
    public Page<DelegateItem> pending(ConfirmQuery query) {
        QueryWrapper<DelegateItem> qw = query.getQueryWrapper();
        qw.eq("detail_status", "completed")
                .and(w -> w.isNull("confm_conclusion").or().eq("confm_conclusion", ""));
        return delegateItemMapper.selectPage(query.getMPPage(), qw);
    }

    /** 确认记录-已确认:已有计量确认结论 */
    public Page<DelegateItem> records(ConfirmQuery query) {
        QueryWrapper<DelegateItem> qw = query.getQueryWrapper();
        qw.isNotNull("confm_conclusion").ne("confm_conclusion", "");
        return delegateItemMapper.selectPage(query.getMPPage(), qw);
    }

    /** 执行计量确认(单条) */
    public void confirm(ConfirmDto dto) {
        if (!StringUtils.hasText(dto.getItemId())) {
            throw new BizException("明细ID不能为空");
        }
        if (!StringUtils.hasText(dto.getConfmConclusion())) {
            throw new BizException("计量确认结论不能为空");
        }
        DelegateItem item = delegateItemMapper.selectById(dto.getItemId());
        if (item == null) {
            throw new BizException("委托明细不存在");
        }
        if (!"completed".equals(item.getDetailStatus())) {
            throw new BizException("该明细未完检,不能进行计量确认");
        }
        applyConfirm(item, dto.getConfmConclusion(), dto.getValidDate(), dto.getCertiNo(), dto.getConfmMan());
    }

    /** 批量计量确认:同一结论确认多条;未完检/不存在的跳过并计数 */
    public Map<String, Object> batchConfirm(ConfirmBatchDto dto) {
        if (dto.getItemIds() == null || dto.getItemIds().isEmpty()) {
            throw new BizException("未选择明细");
        }
        if (!StringUtils.hasText(dto.getConfmConclusion())) {
            throw new BizException("计量确认结论不能为空");
        }
        int success = 0;
        List<String> skipped = new ArrayList<>();
        for (String id : dto.getItemIds()) {
            DelegateItem item = delegateItemMapper.selectById(id);
            if (item == null || !"completed".equals(item.getDetailStatus())) {
                skipped.add(id);
                continue;
            }
            applyConfirm(item, dto.getConfmConclusion(), dto.getValidDate(), dto.getCertiNo(), dto.getConfmMan());
            success++;
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("total", dto.getItemIds().size());
        res.put("success", success);
        res.put("skipped", skipped.size());
        res.put("skippedIds", skipped);
        return res;
    }

    /** 计量确认核心:写明细 + 反写器具(不合格→停用,否则在用) */
    private void applyConfirm(DelegateItem item, String conclusion, Date validDate, String certiNo, String confmMan) {
        item.setConfmConclusion(conclusion);
        if (validDate != null) {
            item.setValidDate(validDate);
        }
        if (StringUtils.hasText(certiNo)) {
            item.setCertiNo(certiNo);
        }
        item.setConfmMan(confmMan);
        delegateItemMapper.updateById(item);

        if (StringUtils.hasText(item.getMeterId())) {
            Meter m = meterMapper.selectById(item.getMeterId());
            if (m != null) {
                m.setConfmConclusion(conclusion);
                if (item.getValidDate() != null) {
                    m.setValidDate(item.getValidDate());
                }
                if (StringUtils.hasText(item.getCertiNo())) {
                    m.setCertiNo(item.getCertiNo());
                }
                m.setTransStatus("unqualified".equals(conclusion) ? "stopped" : "in_use");
                meterMapper.updateById(m);
            }
        }
    }

}
