package cc.oofo.biz.org.service;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.BeanUtils;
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

/**
 * 机构 Service
 *
 * @author jlqj 重构
 */
@Service
@Transactional
public class OrgService extends BaseService<Org> {

    public Page<Org> page(OrgQuery query) {
        Page<Org> p = page(query.getMPPage(), query.getQueryWrapper());
        enrichPidName(p.getRecords());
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
        return list(query.getQueryWrapper());
    }

    /** 已审核通过的检定机构列表(不受数据权限限制) */
    public List<Org> institutions() {
        return ((cc.oofo.biz.org.mapper.OrgMapper) baseMapper).selectInstitutions();
    }

    public void add(OrgSaveDto dto) {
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
        if (getById(dto.getId()) == null) {
            throw new BizException("机构不存在");
        }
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

}
