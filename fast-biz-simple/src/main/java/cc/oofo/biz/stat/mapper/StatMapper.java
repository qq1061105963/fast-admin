package cc.oofo.biz.stat.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import cc.oofo.biz.stat.entity.dto.VerificationReportRow;
import cc.oofo.utils.context.DataScopeContext;

/**
 * 统计聚合 Mapper(多表 LEFT JOIN + GROUP BY,XML 维护)。
 *
 * <p>本 mapper <b>未登记</b>到 {@code DataScopeHandler.ORG_COLUMN},不会被 F1 拦截器自动注入机构过滤
 * (多表 join 自动注入会列名歧义),故数据范围由 Service 读取 {@link DataScopeContext} 显式下传、在 XML 内手动过滤。
 *
 * @author jlqj 重构
 */
@Mapper
public interface StatMapper {

    /**
     * 检定情况汇总(标量聚合):按维度分组的件数/合格数/不合格数/站内/站外。
     *
     * @param dimension district(辖区) | organization(单位) | meter_name(器具名称)
     * @param startDate 检校完成日期下界(yyyy-MM-dd,可空)
     * @param endDate   检校完成日期上界(yyyy-MM-dd,可空)
     * @param scope     数据范围(null=不限)
     */
    List<VerificationReportRow> verificationReport(
            @Param("dimension") String dimension,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("scope") DataScopeContext scope);

    /**
     * 检定情况汇总(细分聚合):按维度键 + 专业/用途码分组的件数,用于回填每行 breakdown。
     * 返回每行 {@code {dimKey, code, cnt}}。
     */
    List<Map<String, Object>> verificationBreakdown(
            @Param("dimension") String dimension,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("scope") DataScopeContext scope);
}
