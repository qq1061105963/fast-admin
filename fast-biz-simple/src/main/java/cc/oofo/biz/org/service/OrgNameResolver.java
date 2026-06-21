package cc.oofo.biz.org.service;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import cc.oofo.biz.org.entity.Org;
import cc.oofo.biz.org.mapper.OrgMapper;
import lombok.RequiredArgsConstructor;

/**
 * 机构名称解析器(列表 join 名称展示用)。
 *
 * <p>批量把机构ID解析为名称,供各模块列表把外键 KSUID 显示成机构名。
 * 走 {@link OrgMapper#selectNamesByIds}(已 @InterceptorIgnore 跳过 F1),
 * 故被引用机构(检定机构/付款单位等)即使不在当前用户数据范围内,名称也能取全。
 *
 * @author jlqj 重构
 */
@Component
@RequiredArgsConstructor
public class OrgNameResolver {

    private final OrgMapper orgMapper;

    /** 机构ID集合 → {id: 名称}(去空去重;空集返回空 Map) */
    public Map<String, String> namesByIds(Collection<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        Set<String> clean = ids.stream().filter(StringUtils::hasText).collect(Collectors.toSet());
        if (clean.isEmpty()) {
            return Map.of();
        }
        return orgMapper.selectNamesByIds(clean).stream()
                .collect(Collectors.toMap(Org::getId, Org::getName, (a, b) -> a));
    }
}
