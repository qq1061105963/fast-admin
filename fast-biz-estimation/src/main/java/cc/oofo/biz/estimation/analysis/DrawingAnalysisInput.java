package cc.oofo.biz.estimation.analysis;

import java.util.List;

import cc.oofo.biz.estimation.entity.DrawingPreview;
import cc.oofo.system.file.entity.SysFile;

public record DrawingAnalysisInput(SysFile file, List<DrawingPreview> previews) {
    public DrawingAnalysisInput {
        previews = previews == null ? List.of() : List.copyOf(previews);
    }
}
