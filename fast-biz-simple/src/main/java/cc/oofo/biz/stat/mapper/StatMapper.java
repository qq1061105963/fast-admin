package cc.oofo.biz.stat.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.metadata.IPage;

import cc.oofo.biz.stat.entity.dto.VerificationLedgerRow;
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

    /**
     * 检定台账分页(对应老 statistic.countMeters):强检器具检定明细。
     *
     * @param page      MP 分页对象(分页插件自动改写 count + limit)
     * @param type      明细状态 detail_status(returned/accepted/completed),空=全部
     * @param profCode  专业码(meter_major),空=不限
     * @param usageCode 用途码(meter_usage),空=不限
     * @param area      辖区 area_code 前缀,空=不限
     * @param startDate 日期下界(completed 按 cplt_time,否则 accept_time)
     * @param endDate   日期上界
     * @param scope     数据范围(null=不限)
     */
    IPage<VerificationLedgerRow> selectLedgerPage(
            IPage<VerificationLedgerRow> page,
            @Param("type") String type,
            @Param("profCode") String profCode,
            @Param("usageCode") String usageCode,
            @Param("area") String area,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("scope") DataScopeContext scope);

    /** 检定台账全量(同筛选,供导出;不分页) */
    List<VerificationLedgerRow> selectLedgerList(
            @Param("type") String type,
            @Param("profCode") String profCode,
            @Param("usageCode") String usageCode,
            @Param("area") String area,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("scope") DataScopeContext scope);

    /** 检定台账总数(同筛选;Service 缓存后跳过 MP 自动 count) */
    long selectLedgerCount(
            @Param("type") String type,
            @Param("profCode") String profCode,
            @Param("usageCode") String usageCode,
            @Param("area") String area,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("scope") DataScopeContext scope);

    /** 取字典 {v:码, l:名}(供导出翻译专业/用途;跳过 F1) */
    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT dict_value AS v, dict_label AS l FROM sys_dict_data "
            + "WHERE dict_type = #{type} AND is_deleted = 0")
    List<Map<String, Object>> selectDict(@Param("type") String type);

    /**
     * 数据范围内的证书数(cert join meter 按 scope 过滤)。
     * 证书表无 org_id 列、未登记 F1 自动拦截,overview 的 certTotal 需经此手动按机构过滤。
     */
    long countCertInScope(@Param("scope") DataScopeContext scope);
}
