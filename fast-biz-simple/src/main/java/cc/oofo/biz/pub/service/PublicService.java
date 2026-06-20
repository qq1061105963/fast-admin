package cc.oofo.biz.pub.service;

import java.time.Duration;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;

import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.mapper.MeterMapper;
import cc.oofo.biz.pub.entity.vo.PublicMeterVo;
import cc.oofo.framework.exception.BizException;
import lombok.RequiredArgsConstructor;

/**
 * 公众查询 Service(脱敏 + 基于 Redis 的固定窗口限流)
 *
 * @author jlqj 重构
 */
@Service
@RequiredArgsConstructor
public class PublicService {

    private final MeterMapper meterMapper;
    private final StringRedisTemplate redis;

    /** 每 IP 每分钟上限(防爬全库) */
    private static final int LIMIT_PER_MIN = 30;

    /** 按器具唯一码查检定信息;限流 + 脱敏;查不到返回 null */
    public PublicMeterVo queryMeter(String code, String ip) {
        checkRate(ip);
        if (!StringUtils.hasText(code)) {
            return null;
        }
        Meter m = meterMapper.selectOne(
                new QueryWrapper<Meter>().eq("met_code", code).last("limit 1"));
        if (m == null) {
            return null;
        }
        PublicMeterVo vo = new PublicMeterVo();
        vo.setMetCode(m.getMetCode());
        vo.setName(m.getName());
        vo.setModel(m.getModel());
        vo.setManufacturer(m.getFacName());
        vo.setCertiNo(m.getCertiNo());
        vo.setConfmConclusion(m.getConfmConclusion());
        vo.setValidDate(m.getValidDate());
        return vo;
    }

    /** 固定窗口限流:key=分钟桶,首次访问设 65s 过期 */
    private void checkRate(String ip) {
        String key = "pub:rl:meter:" + ip + ":" + (System.currentTimeMillis() / 60000);
        Long n = redis.opsForValue().increment(key);
        if (n != null && n == 1L) {
            redis.expire(key, Duration.ofSeconds(65));
        }
        if (n != null && n > LIMIT_PER_MIN) {
            throw new BizException("查询过于频繁,请稍后再试");
        }
    }

}
