package cc.oofo.biz.apply.service;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.apply.entity.Apply;
import cc.oofo.biz.apply.entity.ApplyItem;
import cc.oofo.biz.apply.entity.dto.ApplyAuditDto;
import cc.oofo.biz.apply.entity.dto.ApplyConfirmDto;
import cc.oofo.biz.apply.entity.dto.ApplyCreateDto;
import cc.oofo.biz.apply.entity.query.ApplyQuery;
import cc.oofo.biz.apply.mapper.ApplyItemMapper;
import cc.oofo.biz.apply.mapper.ApplyMapper;
import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.mapper.MeterMapper;
import cc.oofo.biz.meter.service.MeterInfoResolver;
import cc.oofo.biz.org.service.OrgNameResolver;
import cc.oofo.framework.core.service.BaseService;
import cc.oofo.framework.exception.BizException;
import cc.oofo.utils.context.AuditContextHolder;
import lombok.RequiredArgsConstructor;

/**
 * 强检申请 Service
 *
 * @author jlqj 重构
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ApplyService extends BaseService<Apply> {

    private final ApplyItemMapper applyItemMapper;
    private final ApplyMapper applyMapper;
    private final MeterMapper meterMapper;
    private final OrgNameResolver orgNameResolver;
    private final MeterInfoResolver meterInfoResolver;

    public Page<Apply> page(ApplyQuery query) {
        Page<Apply> p = page(query.getMPPage(), query.getQueryWrapper());
        enrichOrgNames(p.getRecords());
        return p;
    }

    /** 列表 join 机构名(申请单位 / 检定机构) */
    private void enrichOrgNames(List<Apply> records) {
        if (CollectionUtils.isEmpty(records)) {
            return;
        }
        List<String> ids = new ArrayList<>();
        records.forEach(a -> {
            ids.add(a.getApplyOrgId());
            ids.add(a.getInstitId());
        });
        Map<String, String> names = orgNameResolver.namesByIds(ids);
        records.forEach(a -> {
            a.setApplyOrgName(names.get(a.getApplyOrgId()));
            a.setInstitName(names.get(a.getInstitId()));
        });
    }

    public Apply detail(String id) {
        Apply entity = getById(id);
        if (entity == null) {
            throw new BizException("申请单不存在");
        }
        return entity;
    }

    /** 按申请单查器具明细(C7:join 器具名称/型号/出厂编号) */
    public List<ApplyItem> items(String applyId) {
        List<ApplyItem> list = applyItemMapper.selectList(
                new QueryWrapper<ApplyItem>().eq("apply_id", applyId));
        enrichMeterInfo(list);
        return list;
    }

    /** 明细 join 器具信息(名称/型号/出厂编号),走 MeterInfoResolver 绕 F1 */
    private void enrichMeterInfo(List<ApplyItem> items) {
        if (CollectionUtils.isEmpty(items)) {
            return;
        }
        Map<String, Meter> meters = meterInfoResolver.infoByIds(
                items.stream().map(ApplyItem::getMeterId).collect(Collectors.toList()));
        items.forEach(it -> {
            Meter m = meters.get(it.getMeterId());
            if (m != null) {
                it.setMeterName(m.getName());
                it.setMeterModel(m.getModel());
                it.setMeterFacCode(m.getFacCode());
            }
        });
    }

    public void del(String id) {
        if (getById(id) == null) {
            throw new BizException("申请单不存在");
        }
        removeById(id);
    }

    /** 单步审核(通过 approved / 驳回 rejected) */
    public void audit(ApplyAuditDto dto) {
        Apply apply = getById(dto.getId());
        if (apply == null) {
            throw new BizException("申请单不存在");
        }
        // 对齐 apply_audit_status 字典:passed 审核通过 / rejected_or_cancelled 撤销·未通过
        String status = dto.getAuditStatus();
        if (!"passed".equals(status) && !"rejected_or_cancelled".equals(status)) {
            throw new BizException("审核结果非法(仅 passed/rejected_or_cancelled)");
        }
        apply.setAuditStatus(status);
        apply.setInstitPeo(dto.getInstitPeo());
        apply.setInstitDate(new Date());
        apply.setOpinion(dto.getOpinion());
        updateById(apply);
    }

    /** 对明细确认强检/非强检(strg_result 确认维度,与 audit_status 审批维度独立) */
    public void confirmStrg(ApplyConfirmDto dto) {
        ApplyItem item = applyItemMapper.selectById(dto.getItemId());
        if (item == null) {
            throw new BizException("申请明细不存在");
        }
        item.setStrgResult(dto.getStrgResult());
        applyItemMapper.updateById(item);
    }

    /**
     * 备案登记(新增备案单)。对照老 addApply:
     * 申请单位=当前登录机构,单号自动生成(A+yyMMdd+流水),type 固定强检,审批状态 pending。
     * 规则:器具非空 + 检定机构非空 + 器具须属本机构;建主表+明细+回写器具申请人/申请日期。返回新单 id。
     */
    @Transactional
    public String create(ApplyCreateDto dto) {
        if (dto.getMeterIds() == null || dto.getMeterIds().isEmpty()) {
            throw new BizException("请添加备案器具");
        }
        if (!StringUtils.hasText(dto.getInstitId())) {
            throw new BizException("请选择检定机构");
        }
        String applyOrgId = currentOrgId();
        String userId = AuditContextHolder.getUserIdOrDefault(null);

        Set<String> meterIds = dto.getMeterIds().stream()
                .filter(StringUtils::hasText)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
        if (meterIds.isEmpty()) {
            throw new BizException("请添加备案器具");
        }
        List<Meter> meters = meterMapper.selectBatchIds(meterIds);
        if (meters.size() != meterIds.size()) {
            throw new BizException("存在无效器具");
        }
        for (Meter m : meters) {
            if (!applyOrgId.equals(m.getOrgId())) {
                throw new BizException("仅可备案本机构器具:" + m.getName());
            }
        }
        // 重复备案校验:器具不可同时在多个待审备案单(对照老 isApplyingMeter)
        List<String> inPending = applyMapper.selectPendingMeterIds(meterIds);
        if (!inPending.isEmpty()) {
            throw new BizException("有 " + inPending.size() + " 件器具已在待审备案单中,不可重复备案");
        }

        Apply apply = new Apply();
        apply.setApplyNo(genApplyNo(applyOrgId));
        apply.setApplyOrgId(applyOrgId);
        apply.setInstitId(dto.getInstitId());
        apply.setAuditStatus("pending");
        apply.setInspeLocation(dto.getInspeLocation());
        apply.setApplyPeo(userId);
        apply.setOriginator(userId);
        apply.setApplyDate(new Date());
        apply.setOpinion(dto.getOpinion());
        apply.setRemarks(dto.getRemarks());
        apply.setAttachment(dto.getAttachment());
        save(apply);

        Date now = new Date();
        for (String meterId : meterIds) {
            ApplyItem item = new ApplyItem();
            item.setApplyId(apply.getId());
            item.setMeterId(meterId);
            item.setAuditStatus("pending");
            applyItemMapper.insert(item);
            // 回写器具:申请人/申请日期(对照老 t_meters.applicant/applidate)
            meterMapper.update(null, new UpdateWrapper<Meter>()
                    .set("applicant", userId).set("appli_date", now).eq("id", meterId));
        }
        return apply.getId();
    }

    /**
     * 自动审批(定时任务/手动触发):扫描待审(pending)备案单,逐单判定其器具是否满足
     * 强检目录(is_compulsory_meter) + 检定完成(有 completed 检定明细) + 证书在有效期内(valid_date>now);
     * 整单全部器具满足 → 自动通过(主表+明细 audit_status=passed,审批人=auto);否则保持 pending 转人工。
     *
     * @return 本轮自动通过的备案单数
     */
    @Transactional
    public int autoAudit() {
        // 每轮上限 500,最新提交优先(desc):历史迁移积压约 1.4 万 pending 多为证书过期永不满足,
        // 若 asc 会反复占名额令新单饿死;desc 保证新提交备案单及时被自动审批,老的偶尔扫到无害。
        List<Apply> pendings = list(new QueryWrapper<Apply>()
                .eq("audit_status", "pending").orderByDesc("created_at").last("LIMIT 500"));
        int passed = 0;
        for (Apply apply : pendings) {
            List<ApplyItem> items = applyItemMapper.selectList(
                    new QueryWrapper<ApplyItem>().eq("apply_id", apply.getId()));
            Set<String> meterIds = items.stream().map(ApplyItem::getMeterId)
                    .filter(StringUtils::hasText)
                    .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
            if (meterIds.isEmpty()) {
                continue;
            }
            // 整单所有器具都满足条件才自动通过
            if (applyMapper.countAutoAuditEligible(meterIds) == meterIds.size()) {
                apply.setAuditStatus("passed");
                apply.setInstitPeo("auto");
                apply.setInstitDate(new Date());
                apply.setOpinion("系统自动审批通过(强检+已检定+证书有效)");
                updateById(apply);
                applyItemMapper.update(null, new UpdateWrapper<ApplyItem>()
                        .set("audit_status", "passed").eq("apply_id", apply.getId()));
                passed++;
            }
        }
        return passed;
    }

    /** 可备案器具(本机构 + 在用 + 自身强检 + 未在待审备案中),供备案登记选器具 */
    public Page<Meter> selectableMeters(String name, long page, long pageSize) {
        QueryWrapper<Meter> qw = new QueryWrapper<Meter>()
                .eq("org_id", currentOrgId())
                .eq("trans_status", "in_use")
                .eq("is_compulsory_meter", 1)
                // 排除已在待审(pending)备案单中的器具,避免重复备案
                .notExists("SELECT 1 FROM biz_apply_item ai JOIN biz_apply a ON a.id = ai.apply_id "
                        + "WHERE ai.meter_id = biz_meter.id AND a.audit_status = 'pending' "
                        + "AND a.is_deleted = 0 AND ai.is_deleted = 0");
        if (StringUtils.hasText(name)) {
            qw.like("name", name);
        }
        return meterMapper.selectPage(new Page<>(page <= 0 ? 1 : page, pageSize <= 0 ? 20 : pageSize), qw);
    }

    /** 当前登录用户所属机构 */
    private String currentOrgId() {
        String userId = AuditContextHolder.getUserIdOrDefault(null);
        if (!StringUtils.hasText(userId)) {
            throw new BizException("未登录");
        }
        String orgId = applyMapper.selectUserOrgId(userId);
        if (!StringUtils.hasText(orgId)) {
            throw new BizException("当前用户未关联机构");
        }
        return orgId;
    }

    /** 生成备案单号 A+yyMMdd+4位流水(按机构最大单号末4位+1) */
    private String genApplyNo(String applyOrgId) {
        String prefix = "A" + new SimpleDateFormat("yyMMdd").format(new Date());
        String max = applyMapper.selectMaxApplyNo(applyOrgId);
        int seq = 1;
        if (StringUtils.hasText(max) && max.length() >= 4) {
            try {
                seq = Integer.parseInt(max.substring(max.length() - 4)) + 1;
            } catch (NumberFormatException ignore) {
                // 末4位非数字 → 从1开始
            }
        }
        return prefix + String.format("%04d", seq);
    }

}
