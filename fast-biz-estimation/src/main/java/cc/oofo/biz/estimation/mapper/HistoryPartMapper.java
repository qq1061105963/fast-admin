package cc.oofo.biz.estimation.mapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import cc.oofo.biz.estimation.entity.HistoryPart;
import cc.oofo.framework.core.mapper.BaseMapper;
@Mapper public interface HistoryPartMapper extends BaseMapper<HistoryPart> {
    int batchUpsert(@Param("list") List<HistoryPart> parts);
}
