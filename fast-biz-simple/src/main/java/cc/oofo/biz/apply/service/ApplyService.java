package cc.oofo.biz.apply.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.Date;

import cc.oofo.biz.apply.entity.Apply;
import cc.oofo.biz.apply.entity.ApplyItem;
import cc.oofo.biz.apply.entity.dto.ApplyAuditDto;
import cc.oofo.biz.apply.entity.dto.ApplyConfirmDto;
import cc.oofo.biz.apply.entity.query.ApplyQuery;
import cc.oofo.biz.apply.mapper.ApplyItemMapper;
import cc.oofo.biz.org.service.OrgNameResolver;
import cc.oofo.framework.core.service.BaseService;
import cc.oofo.framework.exception.BizException;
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
    private final OrgNameResolver orgNameResolver;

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

    /** 按申请单查器具明细 */
    public List<ApplyItem> items(String applyId) {
        return applyItemMapper.selectList(
                new QueryWrapper<ApplyItem>().eq("apply_id", applyId));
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

}
