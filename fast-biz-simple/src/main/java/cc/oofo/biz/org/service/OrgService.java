package cc.oofo.biz.org.service;

import java.util.Date;
import java.util.List;

import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.org.entity.Org;
import cc.oofo.biz.org.entity.dto.OrgAuditDto;
import cc.oofo.biz.org.entity.dto.OrgSaveDto;
import cc.oofo.biz.org.entity.query.OrgQuery;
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
        return page(query.getMPPage(), query.getQueryWrapper());
    }

    public List<Org> list(OrgQuery query) {
        return list(query.getQueryWrapper());
    }

    /** 已审核通过的检定机构列表(不受数据权限限制) */
    public List<Org> institutions() {
        return ((cc.oofo.biz.org.mapper.OrgMapper) baseMapper).selectInstitutions();
    }

    public void add(OrgSaveDto dto) {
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
        Org entity = new Org();
        BeanUtils.copyProperties(dto, entity);
        updateById(entity);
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
