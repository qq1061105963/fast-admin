package cc.oofo.biz.estimation.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_process")
public class ProcessDefinition extends BaseEntity<ProcessDefinition> {
    private String code;
    private String name;
    private String category;
    private String machineClass;
    private String defaultEquipmentCode;
    private Boolean enabled;
    private String remark;
}
