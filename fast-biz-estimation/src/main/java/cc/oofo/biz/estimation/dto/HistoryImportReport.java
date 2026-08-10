package cc.oofo.biz.estimation.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;

@Data
public class HistoryImportReport {
    private int totalRows;
    private int partCount;
    private int stepCount;
    private int skippedRows;
    private List<String> warnings = new ArrayList<>();
}
