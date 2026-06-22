package cc.oofo.biz.apply.entity.dto;

import java.util.List;

import lombok.Data;

/**
 * 备案登记(新增备案单)入参。
 * 对照老 CompulsoryApply.addApply:申请单位=当前登录机构(后端取),单号自动生成,type 固定强检。
 *
 * @author jlqj 重构
 */
@Data
public class ApplyCreateDto {

    /** 检定机构(必填;前端从已审核检定机构下拉) */
    private String institId;

    /** 送检方式(dict,可空) */
    private String inspeLocation;

    /** 备注/意见 */
    private String opinion;

    /** 备注 */
    private String remarks;

    /** 附件(老路径串,迁移后改挂 sys_file) */
    private String attachment;

    /** 备案器具ID列表(必填,须属本机构) */
    private List<String> meterIds;
}
