package cc.oofo.biz.estimation.mapper;
import java.sql.Timestamp;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import cc.oofo.biz.estimation.entity.HistoryStep;
import cc.oofo.framework.core.mapper.BaseMapper;
@Mapper public interface HistoryStepMapper extends BaseMapper<HistoryStep> {
    int deletePreviousVersionsByHistoryPartIds(@Param("ids") List<String> historyPartIds);
    int softDeleteActiveByHistoryPartIds(@Param("ids") List<String> historyPartIds,
            @Param("updatedBy") String updatedBy, @Param("updatedId") String updatedId,
            @Param("updatedAt") Timestamp updatedAt);
    int batchInsert(@Param("list") List<HistoryStep> steps);
}
