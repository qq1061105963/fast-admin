package cc.oofo.biz.ecqs.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

/**
 * E-CQS 对接配置(jlqj.ecqs.*)。
 *
 * <p>替代老系统 sysConfig.properties 明文硬编码凭据 + 单租户魔数。
 * usercode/password 是生产凭据 → 由运维通过环境变量/外部 secret 注入,**仓库里留空**。
 * enabled 默认 false:整模块默认停用(与老系统现状一致——拉取从未启用、完检上报口径待确认)。
 *
 * @author jlqj 重构
 */
@Data
@Component
@ConfigurationProperties(prefix = "jlqj.ecqs")
public class EcqsProperties {

    /** 总开关(默认 false,保持老系统停用现状) */
    private boolean enabled = false;

    /** WebService WSDL 地址(懒加载,配置化) */
    private String wsdlUrl;

    /** E-CQS 接口账号(生产凭据,运维注入,勿入库) */
    private String usercode;

    /** E-CQS 接口密码(生产凭据,运维注入,勿入库) */
    private String password;

    /**
     * 完检上报触发口径(where_from 命中值,逗号分隔)。
     * ⚠️ 老代码写死 "3"(待客户确认是否应为 "5,6")→ 配置化,确认后改此项即可。
     */
    private String completeTrigger = "3";

    /** 入站拉取 cron(默认空=停用) */
    private String pullCron;

    /** 出站补传 cron(默认空=停用) */
    private String pushCron;

    // ---- 单租户固定值(老系统硬编码,迁配置;承检机构=包头市产品质量计量检测所) ----
    /** 承检机构 org id(老 b0d509ae65fa4c97a8fdfa73f17e6d3a → 新 biz_org KSUID) */
    private String veriOrgId;
    /** 承检机构统一信用代码(老 12150200460140776B) */
    private String veriCode = "12150200460140776B";
    /** 承检机构名称 */
    private String veriName = "包头市检验检测中心";
    /** 行政区划(老 areacode 150201) */
    private String areaCode = "150201";
    /** 使用地址区划(老 useAddrCode 150200) */
    private String useAddrCode = "150200";
    /** E-CQS 新建单位默认行业(老写死 "3" 制造业) */
    private String defaultIndustry = "3";
}
