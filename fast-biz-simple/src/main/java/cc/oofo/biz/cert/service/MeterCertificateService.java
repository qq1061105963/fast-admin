package cc.oofo.biz.cert.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.biz.cert.entity.MeterCertificate;
import cc.oofo.biz.cert.entity.query.MeterCertificateQuery;
import cc.oofo.framework.core.service.BaseService;
import cc.oofo.framework.exception.BizException;

/**
 * 器具证书 Service
 *
 * @author jlqj 重构
 */
@Service
@Transactional
public class MeterCertificateService extends BaseService<MeterCertificate> {

    public Page<MeterCertificate> page(MeterCertificateQuery query) {
        return page(query.getMPPage(), query.getQueryWrapper());
    }

    /** 按器具查证书列表 */
    public List<MeterCertificate> listByMeter(String meterId) {
        return list(new QueryWrapper<MeterCertificate>().eq("meter_id", meterId));
    }

    public void del(String id) {
        if (getById(id) == null) {
            throw new BizException("证书不存在");
        }
        removeById(id);
    }

}
