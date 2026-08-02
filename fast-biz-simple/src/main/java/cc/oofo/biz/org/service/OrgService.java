package cc.oofo.biz.org.service;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.BeanUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.org.entity.Org;
import cc.oofo.biz.org.entity.dto.OrgAuditDto;
import cc.oofo.biz.org.entity.dto.OrgSaveDto;
import cc.oofo.biz.org.entity.query.OrgQuery;
import cc.oofo.biz.org.mapper.OrgMapper;
import cc.oofo.framework.core.service.BaseService;
import cc.oofo.framework.exception.BizException;
import cc.oofo.utils.context.AuditContextHolder;
import cc.oofo.utils.context.DataScopeContext;
import cc.oofo.utils.context.DataScopeContextHolder;
import lombok.RequiredArgsConstructor;

/**
 * 机构 Service
 *
 * @author jlqj 重构
 */
@Service
@Transactional
@RequiredArgsConstructor
public class OrgService extends BaseService<Org> {

    private final JdbcTemplate jdbc;

    public Page<Org> page(OrgQuery query) {
        Page<Org> p = page(query.getMPPage(), query.getQueryWrapper());
        enrichPidName(p.getRecords());
        enrichManageability(p.getRecords());
        return p;
    }

    /** 列表 join 上级机构名(C7;走 selectNamesByIds @InterceptorIgnore 绕 F1,父级可能不在数据范围内) */
    private void enrichPidName(List<Org> records) {
        if (CollectionUtils.isEmpty(records)) {
            return;
        }
        Set<String> pids = records.stream().map(Org::getPid)
                .filter(StringUtils::hasText).collect(Collectors.toSet());
        if (pids.isEmpty()) {
            return;
        }
        Map<String, String> names = ((OrgMapper) baseMapper).selectNamesByIds(pids).stream()
                .collect(Collectors.toMap(Org::getId, Org::getName, (a, b) -> a));
        records.forEach(o -> o.setPidName(names.get(o.getPid())));
    }

    public List<Org> list(OrgQuery query) {
        List<Org> records = list(query.getQueryWrapper());
        enrichManageability(records);
        return records;
    }

    /** 已审核通过的检定机构列表(不受数据权限限制) */
    public List<Org> institutions() {
        return ((cc.oofo.biz.org.mapper.OrgMapper) baseMapper).selectInstitutions();
    }

    public void add(OrgSaveDto dto) {
        if (isRestricted()) {
            throw new BizException("单位管理员不能新增机构");
        }
        ensureUnique("org_code", dto.getOrgCode(), null);
        ensureUnique("name", dto.getName(), null);
        Org entity = new Org();
        BeanUtils.copyProperties(dto, entity);
        if (entity.getAuditStatus() == null) {
            entity.setAuditStatus("pending");
        }
        save(entity);
    }

    public void update(OrgSaveDto dto) {
        Org existing = getById(dto.getId());
        if (existing == null) {
            throw new BizException("机构不存在");
        }
        ensureManageable(existing.getId());
        ensureUnique("org_code", dto.getOrgCode(), dto.getId());
        ensureUnique("name", dto.getName(), dto.getId());
        Org entity = new Org();
        BeanUtils.copyProperties(dto, entity);
        updateById(entity);
    }

    /** 唯一性校验(信用代码/单位名全局唯一,对照老 checkorgcode/checkorgname),重复则抛异常 */
    private void ensureUnique(String column, String value, String excludeId) {
        if (!StringUtils.hasText(value)) {
            return;
        }
        long n = ((cc.oofo.biz.org.mapper.OrgMapper) baseMapper).countByField(column, value, excludeId);
        if (n > 0) {
            throw new BizException(("org_code".equals(column) ? "统一社会信用代码" : "单位名称") + "已存在");
        }
    }

    /** 唯一性查询(供前端实时校验):field=orgCode/name;返回是否可用(唯一) */
    public boolean isUnique(String field, String value, String excludeId) {
        if (!StringUtils.hasText(value)) {
            return true;
        }
        String column = "orgCode".equals(field) ? "org_code" : "name".equals(field) ? "name" : null;
        if (column == null) {
            return true;
        }
        return ((cc.oofo.biz.org.mapper.OrgMapper) baseMapper).countByField(column, value, excludeId) == 0;
    }

    public void del(String id) {
        if (isRestricted()) {
            throw new BizException("单位管理员不能删除机构");
        }
        if (getById(id) == null) {
            throw new BizException("机构不存在");
        }
        removeById(id);
    }

    /**
     * 注册审核(单步:通过 approved / 驳回 rejected)。
     * 老的编码中心备案 / 检道回执属外部对接,随 E5 后补。
     */
    public void audit(OrgAuditDto dto) {
        Org org = getById(dto.getId());
        if (org == null) {
            throw new BizException("机构不存在");
        }
        String status = dto.getAuditStatus();
        if (!"approved".equals(status) && !"rejected".equals(status)) {
            throw new BizException("审核结果非法(仅 approved/rejected)");
        }
        org.setAuditStatus(status);
        org.setAuditDate(new Date());
        org.setAuditPerson(dto.getAuditPerson());
        updateById(org);
    }

    private void enrichManageability(List<Org> records) {
        if (CollectionUtils.isEmpty(records)) {
            return;
        }
        if (!isRestricted()) {
            records.forEach(org -> org.setManageable(true));
            return;
        }
        String ownOrgId = currentOrgId();
        records.forEach(org -> org.setManageable(ownOrgId.equals(org.getId())));
    }

    private void ensureManageable(String orgId) {
        if (isRestricted() && !currentOrgId().equals(orgId)) {
            throw new BizException("只能维护本单位信息");
        }
    }

    private boolean isRestricted() {
        DataScopeContext scope = DataScopeContextHolder.get();
        return scope == null || scope.isRestricted();
    }

    private String currentOrgId() {
        String userId = AuditContextHolder.getUserIdOrDefault(null);
        if (!StringUtils.hasText(userId) || "NOT_LOGIN".equals(userId)) {
            throw new BizException("当前登录状态无效");
        }
        List<String> orgIds = jdbc.queryForList(
                "SELECT org_id FROM sys_user WHERE id=? AND is_deleted=0", String.class, userId);
        String orgId = orgIds.isEmpty() ? null : orgIds.get(0);
        if (!StringUtils.hasText(orgId)) {
            throw new BizException("当前账号未关联单位");
        }
        return orgId;
    }

}
