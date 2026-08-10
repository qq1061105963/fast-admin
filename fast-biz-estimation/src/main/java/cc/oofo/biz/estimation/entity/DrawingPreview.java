package cc.oofo.biz.estimation.entity;

import com.baomidou.mybatisplus.annotation.TableName;

import cc.oofo.framework.core.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_est_drawing_preview")
public class DrawingPreview extends BaseEntity<DrawingPreview> {
    private String taskId;
    private String sourceFileId;
    private Integer analysisGeneration;
    private Integer pageNo;
    private Integer pageCount;
    private String previewFileId;
    private Integer width;
    private Integer height;
    private Long size;
}
