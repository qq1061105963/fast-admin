package cc.oofo.biz.estimation.dto;
import lombok.Data;
@Data public class MasterQuery { private long page = 1; private long pageSize = 20; private String keyword; private String status; }
