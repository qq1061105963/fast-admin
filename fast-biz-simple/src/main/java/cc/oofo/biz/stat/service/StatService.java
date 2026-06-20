package cc.oofo.biz.stat.service;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;

import cc.oofo.biz.apply.entity.Apply;
import cc.oofo.biz.apply.mapper.ApplyMapper;
import cc.oofo.biz.cert.mapper.MeterCertificateMapper;
import cc.oofo.biz.delegate.entity.Delegate;
import cc.oofo.biz.delegate.mapper.DelegateMapper;
import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.mapper.MeterMapper;
import cc.oofo.biz.org.mapper.OrgMapper;
import cc.oofo.biz.stat.entity.dto.StatOverviewDto;
import lombok.RequiredArgsConstructor;

/**
 * 统计 Service(首页概览:复用各模块 mapper 的 selectCount)
 *
 * @author jlqj 重构
 */
@Service
@RequiredArgsConstructor
public class StatService {

    private final OrgMapper orgMapper;
    private final MeterMapper meterMapper;
    private final DelegateMapper delegateMapper;
    private final ApplyMapper applyMapper;
    private final MeterCertificateMapper certMapper;

    public StatOverviewDto overview() {
        StatOverviewDto d = new StatOverviewDto();
        d.setOrgTotal(orgMapper.selectCount(null));
        d.setMeterTotal(meterMapper.selectCount(null));
        d.setMeterInUse(meterMapper.selectCount(new QueryWrapper<Meter>().eq("trans_status", "in_use")));
        d.setDelegateTotal(delegateMapper.selectCount(null));
        d.setDelegateCompleted(
                delegateMapper.selectCount(new QueryWrapper<Delegate>().eq("order_status", "completed")));
        d.setApplyTotal(applyMapper.selectCount(null));
        d.setApplyPending(applyMapper.selectCount(new QueryWrapper<Apply>().eq("audit_status", "pending")));
        d.setCertTotal(certMapper.selectCount(null));
        return d;
    }

}
