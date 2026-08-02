package cc.oofo.biz.dept.service;

import java.util.List;

import org.springframework.beans.BeanUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.dept.entity.Dept;
import cc.oofo.biz.dept.entity.dto.DeptSaveDto;
import cc.oofo.biz.dept.entity.query.DeptQuery;
import cc.oofo.framework.core.service.BaseService;
import cc.oofo.framework.exception.BizException;
import cc.oofo.utils.context.AuditContextHolder;
import cc.oofo.utils.context.DataScopeContext;
import cc.oofo.utils.context.DataScopeContextHolder;
import lombok.RequiredArgsConstructor;

/**
 * 业务部门 Service
 *
 * @author jlqj 重构
 */
@Service
@Transactional
@RequiredArgsConstructor
public class DeptService extends BaseService<Dept> {

    private final JdbcTemplate jdbc;

    public Page<Dept> page(DeptQuery query) {
        var wrapper = query.getQueryWrapper();
        if (isRestricted()) {
            wrapper.eq("org_id", currentOrgId());
        }
        return page(query.getMPPage(), wrapper);
    }

    public List<Dept> list(DeptQuery query) {
        var wrapper = query.getQueryWrapper();
        if (isRestricted()) {
            wrapper.eq("org_id", currentOrgId());
        }
        return list(wrapper);
    }

    /** 按机构取部门(绕 F1,委托新增"检定单位部门"下拉) */
    public List<Dept> byOrg(String orgId) {
        return ((cc.oofo.biz.dept.mapper.DeptMapper) baseMapper).selectByOrg(orgId);
    }

    public void add(DeptSaveDto dto) {
        Dept entity = new Dept();
        BeanUtils.copyProperties(dto, entity);
        entity.setOrgId(resolveOrgId(dto.getOrgId()));
        ensureUniqueName(entity.getName(), entity.getOrgId(), null);
        if (entity.getStatus() == null) {
            entity.setStatus(true);
        }
        if (entity.getIsResponDept() == null) {
            entity.setIsResponDept(false);
        }
        entity.setAncestors(buildAncestors(dto.getPid(), entity.getOrgId(), null));
        save(entity);
    }

    public void update(DeptSaveDto dto) {
        Dept existing = getById(dto.getId());
        if (existing == null) {
            throw new BizException("部门不存在");
        }
        ensureManagedOrg(existing.getOrgId());
        Dept entity = new Dept();
        BeanUtils.copyProperties(dto, entity);
        entity.setOrgId(existing.getOrgId());
        ensureUniqueName(entity.getName(), entity.getOrgId(), dto.getId());
        entity.setAncestors(buildAncestors(dto.getPid(), entity.getOrgId(), dto.getId()));
        updateById(entity);
    }

    public void del(String id) {
        Dept existing = getById(id);
        if (existing == null) {
            throw new BizException("部门不存在");
        }
        ensureManagedOrg(existing.getOrgId());
        if (query().eq("pid", id).exists()) {
            throw new BizException("该部门存在子部门,无法删除");
        }
        removeById(id);
    }

    /** 由父部门推导 ancestors(父.ancestors + 父id) */
    private String buildAncestors(String pid, String orgId, String currentId) {
        if (pid == null || pid.isEmpty()) {
            return "";
        }
        if (pid.equals(currentId)) {
            throw new BizException("上级部门不能选择当前部门");
        }
        Dept parent = getById(pid);
        if (parent == null) {
            throw new BizException("上级部门不存在");
        }
        if (!orgId.equals(parent.getOrgId())) {
            throw new BizException("上级部门必须属于同一单位");
        }
        if (currentId != null && parent.getAncestors() != null
                && java.util.Arrays.asList(parent.getAncestors().split(",")).contains(currentId)) {
            throw new BizException("上级部门不能选择当前部门的下级");
        }
        String pa = parent.getAncestors();
        return (pa == null || pa.isEmpty()) ? parent.getId() : pa + "," + parent.getId();
    }

    private void ensureUniqueName(String name, String orgId, String excludeId) {
        if (name == null || name.isBlank()) {
            throw new BizException("部门名称不能为空");
        }
        var wrapper = query().eq("org_id", orgId).eq("name", name.trim());
        if (excludeId != null && !excludeId.isBlank()) {
            wrapper.ne("id", excludeId);
        }
        if (wrapper.exists()) {
            throw new BizException("本单位已存在同名部门");
        }
    }

    /** 受限账号一律使用自身机构，避免通过篡改请求把部门写到其他单位。 */
    private String resolveOrgId(String requestedOrgId) {
        if (isRestricted() || requestedOrgId == null || requestedOrgId.isBlank()) {
            return currentOrgId();
        }
        return requestedOrgId;
    }

    private void ensureManagedOrg(String orgId) {
        if (isRestricted() && !currentOrgId().equals(orgId)) {
            throw new BizException("只能管理本单位部门");
        }
    }

    private boolean isRestricted() {
        DataScopeContext scope = DataScopeContextHolder.get();
        return scope == null || scope.isRestricted();
    }

    private String currentOrgId() {
        String orgId = jdbc.queryForObject("SELECT org_id FROM sys_user WHERE id=? AND is_deleted=0",
                String.class, currentUserId());
        if (orgId == null || orgId.isBlank()) {
            throw new BizException("当前账号未关联单位");
        }
        return orgId;
    }

    private String currentUserId() {
        String userId = AuditContextHolder.getUserIdOrDefault(null);
        if (userId == null || userId.isBlank() || "NOT_LOGIN".equals(userId)) {
            throw new BizException("当前登录状态无效");
        }
        return userId;
    }

}
