package cc.oofo.biz.orgrelation.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;

import cc.oofo.biz.orgrelation.entity.OrgRelation;
import cc.oofo.biz.orgrelation.entity.vo.OrgRelationVo;
import cc.oofo.biz.orgrelation.mapper.OrgRelationMapper;
import cc.oofo.framework.core.service.BaseService;
import cc.oofo.framework.exception.BizException;
import cc.oofo.utils.context.AuditContextHolder;
import lombok.RequiredArgsConstructor;

/**
 * 机构审批关系 Service(我的审批单位/检定机构维护)。
 *
 * <p>{@code applyOrgId} 强制为当前登录用户机构,天然隔离本机构数据(不依赖 F1 拦截器)。
 *
 * @author jlqj 重构
 */
@Service
@RequiredArgsConstructor
public class OrgRelationService extends BaseService<OrgRelation> {

    private final OrgRelationMapper orgRelationMapper;

    /** 我的审批/监管单位列表 */
    public List<OrgRelationVo> myRelations(String relType, String orgName) {
        return orgRelationMapper.selectMyRelations(currentOrgId(), relType, orgName);
    }

    /** 可添加的机构(检定/监管 + 已审核 + 未绑定) */
    public List<Map<String, Object>> selectable(String orgName) {
        return orgRelationMapper.selectSelectable(currentOrgId(), orgName);
    }

    /** 批量绑定审批单位(去重已存在;relType 空=instit) */
    @Transactional
    public void batchAdd(List<String> institIds, String relType) {
        if (institIds == null || institIds.isEmpty()) {
            throw new BizException("未选择机构");
        }
        String applyOrgId = currentOrgId();
        String rt = StringUtils.hasText(relType) ? relType : "instit";
        Set<String> existing = list(new QueryWrapper<OrgRelation>()
                .eq("apply_org_id", applyOrgId).in("instit_id", institIds))
                .stream().map(OrgRelation::getInstitId).collect(Collectors.toSet());
        List<OrgRelation> toSave = new ArrayList<>();
        for (String institId : institIds) {
            if (!StringUtils.hasText(institId) || existing.contains(institId)) {
                continue;
            }
            OrgRelation r = new OrgRelation();
            r.setApplyOrgId(applyOrgId);
            r.setInstitId(institId);
            r.setRelType(rt);
            r.setStatus(true);
            toSave.add(r);
        }
        if (!toSave.isEmpty()) {
            saveBatch(toSave);
        }
    }

    /** 批量解绑(仅限本机构的关系) */
    @Transactional
    public void batchDelete(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BizException("未选择");
        }
        remove(new QueryWrapper<OrgRelation>().eq("apply_org_id", currentOrgId()).in("id", ids));
    }

    /** 当前登录用户所属机构 */
    private String currentOrgId() {
        String userId = AuditContextHolder.getUserIdOrDefault(null);
        if (!StringUtils.hasText(userId)) {
            throw new BizException("未登录");
        }
        String orgId = orgRelationMapper.selectUserOrgId(userId);
        if (!StringUtils.hasText(orgId)) {
            throw new BizException("当前用户未关联机构");
        }
        return orgId;
    }
}
