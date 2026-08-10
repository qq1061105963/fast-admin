package cc.oofo.biz.estimation.analysis;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import cc.oofo.biz.estimation.entity.DrawingPreview;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.service.SysFileService;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class PdfTextDrawingAnalysisProvider implements DrawingAnalysisProvider {
    private static final String KNOWN_FIELD_LABEL =
            "(?:图号|零件号|代号|PART\\s*NO\\.?|图纸版本|版次|REV(?:ISION)?\\.?|"
            + "零件名称|名称|TITLE|材料|材质|MATERIAL|公差|TOLERANCE|粗糙度|ROUGHNESS|\\bRA\\b|"
            + "表面处理|SURFACE\\s*TREATMENT|FINISH|结构特征|孔槽螺纹|FEATURES?|"
            + "技术要求|TECHNICAL\\s+REQUIREMENTS?)";
    private static final String DIMENSION_VALUE =
            "\\d+(?:\\.\\d+)?\\s*[x×X*]\\s*\\d+(?:\\.\\d+)?"
            + "(?:\\s*[x×X*]\\s*\\d+(?:\\.\\d+)?)?";
    private static final String FIELD_VALUE_END =
            "(?=\\s+" + KNOWN_FIELD_LABEL + "[：:]?|\\s+" + DIMENSION_VALUE + "|\\R|$)";
    private static final Pattern PART_NO = Pattern.compile("(?:图号|零件号|代号|PART\\s*NO\\.?)[：: ]*([A-Za-z0-9_.\\-/]{2,64})", Pattern.CASE_INSENSITIVE);
    private static final Pattern PART_NO_FILENAME = Pattern.compile("(?=.*\\d)[A-Za-z0-9_.-]{2,64}");
    private static final Pattern DRAWING_REVISION = Pattern.compile(
            "(?:图纸版本|版次|REV(?:ISION)?\\.?)[：: ]*([A-Za-z0-9_.\\-/]{1,32})", Pattern.CASE_INSENSITIVE);
    private static final Pattern PART_NAME = Pattern.compile(
            "(?:零件名称|名称|TITLE)[：: ]*([^\\n\\r]{2,40}?)" + FIELD_VALUE_END,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MATERIAL = Pattern.compile(
            "(?:材料|材质|MATERIAL)[：: ]*([A-Za-z0-9一-龥_.\\-/ ]{2,40}?)" + FIELD_VALUE_END,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DIMENSIONS = Pattern.compile("(" + DIMENSION_VALUE + ")");
    private static final Pattern TOLERANCE = Pattern.compile(
            "(?:公差|TOLERANCE)[：: ]*([^\\n\\r]{1,120}?)" + FIELD_VALUE_END,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ROUGHNESS = Pattern.compile(
            "(?:粗糙度|ROUGHNESS|\\bRA\\b)[：: ]*([^\\n\\r]{1,80}?)" + FIELD_VALUE_END,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SURFACE_TREATMENT = Pattern.compile(
            "(?:表面处理|SURFACE\\s*TREATMENT|FINISH)[：: ]*([^\\n\\r]{1,120}?)" + FIELD_VALUE_END,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern STRUCTURE_FEATURES = Pattern.compile(
            "(?:结构特征|孔槽螺纹|FEATURES?)[：: ]*([^\\n\\r]{1,300}?)" + FIELD_VALUE_END,
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TECHNICAL_REQUIREMENTS = Pattern.compile(
            "(?:技术要求|TECHNICAL\\s+REQUIREMENTS?)[：:]?([\\s\\S]{0,1000})", Pattern.CASE_INSENSITIVE);

    private final SysFileService fileService;
    private final DrawingOcrProvider ocrProvider;

    @Override
    public String providerName() {
        return "pdf-text-ocr-local";
    }

    @Override
    public String providerVersion() {
        return "1.2";
    }

    @Override
    public DrawingAnalysisResult analyze(DrawingAnalysisInput input) {
        if (input == null || input.file() == null) throw new BizException("待分析PDF不存在");
        try (InputStream in = fileService.download(input.file().getId())) {
            byte[] bytes = in.readAllBytes();
            try (PDDocument document = Loader.loadPDF(bytes)) {
                List<String> pdfPages = extractPages(document);
                Map<String, MatchEvidence> matches = findAll(pdfPages, "PDF_TEXT");
                int pdfFound = keyFieldCount(matches);
                OcrRuntimeStatus ocrStatus = null;
                List<OcrPageResult> ocrPages = new ArrayList<>();
                if ((pdfFound < 3 || blank(value(matches.get("partNo"))))
                        && !input.previews().isEmpty()) {
                    ocrStatus = ocrProvider.status();
                    if ("READY".equals(ocrStatus.status())) {
                        List<String> recognizedPages = recognizePages(input.previews(), ocrPages,
                                document.getNumberOfPages());
                        supplement(matches, findAll(recognizedPages, "OCR"));
                    }
                }
                supplementPartNoFromFilename(matches, input.file().getOriginalName());
                String partNo = value(matches.get("partNo"));
                String drawingRevision = value(matches.get("drawingRevision"));
                String partName = value(matches.get("partName"));
                String material = value(matches.get("materialCode"));
                String dimensions = value(matches.get("dimensions"));
                String tolerance = value(matches.get("toleranceRequirements"));
                String roughness = value(matches.get("surfaceRoughness"));
                String surfaceTreatment = value(matches.get("surfaceTreatment"));
                String structureFeatures = value(matches.get("structureFeatures"));
                String technicalRequirements = value(matches.get("technicalRequirements"));
                int found = count(partNo, partName, material, dimensions);
                BigDecimal confidence = BigDecimal.valueOf(pdfFound)
                        .divide(BigDecimal.valueOf(4), 6, RoundingMode.HALF_UP);
                boolean containsOcrField = matches.values().stream()
                        .anyMatch(evidence -> evidence != null && "OCR".equals(evidence.source()));
                return DrawingAnalysisResult.builder()
                        .partNo(partNo)
                        .drawingRevision(drawingRevision)
                        .partName(partName)
                        .materialCode(material)
                        .materialName(material)
                        .dimensions(dimensions)
                        .toleranceRequirements(tolerance)
                        .surfaceRoughness(roughness)
                        .surfaceTreatment(surfaceTreatment)
                        .structureFeatures(structureFeatures)
                        .technicalRequirements(technicalRequirements)
                        .extractedText(extractedText(pdfPages, ocrPages))
                        .pageCount(document.getNumberOfPages())
                        .confidence(confidence)
                        .fieldConfidences(fieldConfidences(matches))
                        .fieldSources(fieldSources(matches))
                        .fieldEvidence(fieldEvidence(matches))
                        .ocrStatus(ocrStatus)
                        .ocrPages(List.copyOf(ocrPages))
                        .requiresConfirmation(blank(partNo) || found < 3 || containsOcrField)
                        .build();
            }
        } catch (Exception e) {
            throw e instanceof BizException be ? be : new BizException("PDF解析失败: " + e.getMessage());
        }
    }

    private List<String> recognizePages(List<DrawingPreview> previews, List<OcrPageResult> results,
            int pageCount) {
        List<String> pages = new ArrayList<>();
        for (int index = 0; index < pageCount; index++) pages.add("");
        for (DrawingPreview preview : previews.stream()
                .sorted(Comparator.comparing(DrawingPreview::getPageNo)).toList()) {
            if (preview.getPageNo() == null || preview.getPageNo() < 1 || preview.getPageNo() > pageCount
                    || preview.getPreviewFileId() == null) continue;
            OcrPageResult result;
            try (InputStream image = fileService.download(preview.getPreviewFileId())) {
                result = ocrProvider.recognize(preview.getPageNo(), image.readAllBytes());
            } catch (Exception e) {
                result = OcrPageResult.error(preview.getPageNo(),
                        "页面预览读取失败: " + safeMessage(e.getMessage()), 0);
            }
            results.add(result);
            if ("SUCCESS".equals(result.status()) && result.text() != null) {
                pages.set(preview.getPageNo() - 1, normalize(result.text()));
            }
        }
        return pages;
    }

    private static Map<String, MatchEvidence> findAll(List<String> pages, String source) {
        Map<String, MatchEvidence> matches = new LinkedHashMap<>();
        matches.put("partNo", find(PART_NO, pages, 64, source));
        matches.put("drawingRevision", find(DRAWING_REVISION, pages, 32, source));
        matches.put("partName", find(PART_NAME, pages, 40, source));
        matches.put("materialCode", find(MATERIAL, pages, 40, source));
        matches.put("dimensions", find(DIMENSIONS, pages, 80, source));
        matches.put("toleranceRequirements", find(TOLERANCE, pages, 120, source));
        matches.put("surfaceRoughness", find(ROUGHNESS, pages, 80, source));
        matches.put("surfaceTreatment", find(SURFACE_TREATMENT, pages, 120, source));
        matches.put("structureFeatures", find(STRUCTURE_FEATURES, pages, 300, source));
        matches.put("technicalRequirements", find(TECHNICAL_REQUIREMENTS, pages, 1000, source));
        return matches;
    }

    private static void supplement(Map<String, MatchEvidence> target, Map<String, MatchEvidence> supplement) {
        supplement.forEach((field, evidence) -> {
            if (target.get(field) == null && evidence != null) target.put(field, evidence);
        });
    }

    private static void supplementPartNoFromFilename(Map<String, MatchEvidence> matches, String originalName) {
        if (matches.get("partNo") != null || originalName == null || originalName.isBlank()) return;
        String filename = originalName.replace('\\', '/');
        filename = filename.substring(filename.lastIndexOf('/') + 1).trim();
        int extensionIndex = filename.lastIndexOf('.');
        String value = (extensionIndex > 0 ? filename.substring(0, extensionIndex) : filename).trim();
        if (PART_NO_FILENAME.matcher(value).matches()) {
            matches.put("partNo", new MatchEvidence(value, 0, 0, value.length(), "FILE_NAME"));
        }
    }

    private static int keyFieldCount(Map<String, MatchEvidence> matches) {
        return count(value(matches.get("partNo")), value(matches.get("partName")),
                value(matches.get("materialCode")), value(matches.get("dimensions")));
    }

    private static List<String> extractPages(PDDocument document) throws Exception {
        List<String> pages = new ArrayList<>(document.getNumberOfPages());
        for (int page = 1; page <= document.getNumberOfPages(); page++) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(page);
            stripper.setEndPage(page);
            pages.add(normalize(stripper.getText(document)));
        }
        return pages;
    }

    private static MatchEvidence find(Pattern pattern, List<String> pages, int maxLength, String source) {
        for (int pageIndex = 0; pageIndex < pages.size(); pageIndex++) {
            Matcher matcher = pattern.matcher(pages.get(pageIndex));
            if (matcher.find()) {
                String value = limit(matcher.group(1).trim(), maxLength);
                return new MatchEvidence(value, pageIndex + 1, matcher.start(1), matcher.end(1), source);
            }
        }
        return null;
    }

    private static String value(MatchEvidence evidence) {
        return evidence == null ? null : evidence.value();
    }

    private static int count(String... values) {
        int count = 0;
        for (String value : values) if (value != null && !value.isBlank()) count++;
        return count;
    }

    private static Map<String, BigDecimal> fieldConfidences(Map<String, MatchEvidence> matches) {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        matches.forEach((key, evidence) -> result.put(key, evidence == null ? BigDecimal.ZERO
                : "PDF_TEXT".equals(evidence.source()) ? BigDecimal.ONE : null));
        return result;
    }

    private static Map<String, String> fieldSources(Map<String, MatchEvidence> matches) {
        Map<String, String> result = new LinkedHashMap<>();
        matches.forEach((key, evidence) -> result.put(key, evidence == null ? "NOT_FOUND" : evidence.source()));
        return result;
    }

    private static Map<String, DrawingAnalysisResult.FieldEvidence> fieldEvidence(
            Map<String, MatchEvidence> matches) {
        Map<String, DrawingAnalysisResult.FieldEvidence> result = new LinkedHashMap<>();
        matches.forEach((key, evidence) -> {
            if (evidence != null && evidence.pageNumber() > 0) {
                result.put(key, new DrawingAnalysisResult.FieldEvidence(evidence.pageNumber(),
                        evidence.startOffset(), evidence.endOffset(), evidence.value()));
            }
        });
        return result;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String extractedText(List<String> pdfPages, List<OcrPageResult> ocrPages) {
        StringBuilder value = new StringBuilder(String.join("\n", pdfPages));
        for (OcrPageResult page : ocrPages) {
            if ("SUCCESS".equals(page.status()) && page.text() != null && !page.text().isBlank()) {
                if (!value.isEmpty()) value.append('\n');
                value.append("[OCR PAGE ").append(page.pageNumber()).append("]\n").append(page.text());
            }
        }
        return limit(value.toString(), 20000);
    }

    private static String safeMessage(String value) {
        if (value == null || value.isBlank()) return "未知错误";
        String normalized = value.replaceAll("\\s+", " ").trim();
        return limit(normalized, 300);
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return value.replace('\u0000', ' ').replaceAll("[\\t ]+", " ").replaceAll("\\R+", "\n").trim();
    }

    private static String limit(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    private record MatchEvidence(String value, int pageNumber, int startOffset, int endOffset, String source) {
    }
}
