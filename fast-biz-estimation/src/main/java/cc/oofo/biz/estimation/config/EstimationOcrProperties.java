package cc.oofo.biz.estimation.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

@Data
@Component
@ConfigurationProperties(prefix = "estimation.ocr")
public class EstimationOcrProperties {
    private boolean enabled;
    private String executable = "tesseract";
    private List<String> languages = new ArrayList<>(List.of("chi_sim", "eng"));
    private int pageSegmentationMode = 11;
    private Duration timeout = Duration.ofSeconds(30);
    private int maxOutputBytes = 256 * 1024;
    private int maxImageBytes = 12 * 1024 * 1024;
}
