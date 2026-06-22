package cc.oofo.biz.meter.service;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import cc.oofo.biz.meter.entity.Meter;
import cc.oofo.biz.meter.mapper.MeterMapper;
import lombok.RequiredArgsConstructor;

/**
 * 器具信息解析器(委托/备案明细 join 器具名称展示用)。
 *
 * <p>批量把器具ID解析为 {名称/型号/出厂编号},供明细列表把外键 KSUID 显示成器具信息。
 * 走 {@link MeterMapper#selectInfoByIds}(已 @InterceptorIgnore 跳过 F1),
 * 故审核场景下检定机构即使器具不在自身数据范围内,也能取全器具名。
 *
 * @author jlqj 重构
 */
@Component
@RequiredArgsConstructor
public class MeterInfoResolver {

    private final MeterMapper meterMapper;

    /** 器具ID集合 → {id: Meter(仅 name/model/facCode)}(去空去重;空集返回空 Map) */
    public Map<String, Meter> infoByIds(Collection<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        Set<String> clean = ids.stream().filter(StringUtils::hasText).collect(Collectors.toSet());
        if (clean.isEmpty()) {
            return Map.of();
        }
        return meterMapper.selectInfoByIds(clean).stream()
                .collect(Collectors.toMap(Meter::getId, Function.identity(), (a, b) -> a));
    }
}
