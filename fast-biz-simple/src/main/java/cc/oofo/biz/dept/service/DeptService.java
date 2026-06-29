package cc.oofo.biz.dept.service;

import java.util.List;

import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.dept.entity.Dept;
import cc.oofo.biz.dept.entity.dto.DeptSaveDto;
import cc.oofo.biz.dept.entity.query.DeptQuery;
import cc.oofo.framework.core.service.BaseService;
import cc.oofo.framework.exception.BizException;

/**
 * 业务部门 Service
 *
 * @author jlqj 重构
 */
@Service
@Transactional
public class DeptService extends BaseService<Dept> {

    public Page<Dept> page(DeptQuery query) {
        return page(query.getMPPage(), query.getQueryWrapper());
    }

    public List<Dept> list(DeptQuery query) {
        return list(query.getQueryWrapper());
    }

    /** 按机构取部门(绕 F1,委托新增"检定单位部门"下拉) */
    public List<Dept> byOrg(String orgId) {
        return ((cc.oofo.biz.dept.mapper.DeptMapper) baseMapper).selectByOrg(orgId);
    }

    public void add(DeptSaveDto dto) {
        Dept entity = new Dept();
        BeanUtils.copyProperties(dto, entity);
        if (entity.getStatus() == null) {
            entity.setStatus(true);
        }
        if (entity.getIsResponDept() == null) {
            entity.setIsResponDept(false);
        }
        entity.setAncestors(buildAncestors(dto.getPid()));
        save(entity);
    }

    public void update(DeptSaveDto dto) {
        if (getById(dto.getId()) == null) {
            throw new BizException("部门不存在");
        }
        Dept entity = new Dept();
        BeanUtils.copyProperties(dto, entity);
        entity.setAncestors(buildAncestors(dto.getPid()));
        updateById(entity);
    }

    public void del(String id) {
        if (getById(id) == null) {
            throw new BizException("部门不存在");
        }
        if (query().eq("pid", id).exists()) {
            throw new BizException("该部门存在子部门,无法删除");
        }
        removeById(id);
    }

    /** 由父部门推导 ancestors(父.ancestors + 父id) */
    private String buildAncestors(String pid) {
        if (pid == null || pid.isEmpty()) {
            return "";
        }
        Dept parent = getById(pid);
        if (parent == null) {
            throw new BizException("上级部门不存在");
        }
        String pa = parent.getAncestors();
        return (pa == null || pa.isEmpty()) ? parent.getId() : pa + "," + parent.getId();
    }

}
