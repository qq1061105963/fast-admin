package cc.oofo.biz.estimation.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;
import cc.oofo.biz.estimation.entity.DrawingPreview;

@ExtendWith(MockitoExtension.class)
class PdfTextDrawingAnalysisProviderTest {
    @Mock
    private SysFileService fileService;
    @Mock
    private DrawingOcrProvider ocrProvider;

    @Test
    void extractsStructuredFieldsFromTextPdf() throws Exception {
        byte[] pdf = pdf("PART NO: AX-100 REV: B TITLE: BRACKET MATERIAL: AL6061 100x50x20 "
                + "TOLERANCE: +/-0.02 ROUGHNESS: Ra1.6 SURFACE TREATMENT: ANODIZE FEATURES: M6 THREAD");
        SysFile file = new SysFile();
        file.setId("file-1");
        when(fileService.download("file-1")).thenReturn(new ByteArrayInputStream(pdf));

        DrawingAnalysisResult result = new PdfTextDrawingAnalysisProvider(fileService, ocrProvider)
                .analyze(new DrawingAnalysisInput(file, List.of()));

        assertThat(result.getPartNo()).isEqualTo("AX-100");
        assertThat(result.getDrawingRevision()).isEqualTo("B");
        assertThat(result.getPartName()).isEqualTo("BRACKET");
        assertThat(result.getMaterialCode()).isEqualTo("AL6061");
        assertThat(result.getDimensions()).isEqualTo("100x50x20");
        assertThat(result.getToleranceRequirements()).isEqualTo("+/-0.02");
        assertThat(result.getSurfaceRoughness()).isEqualTo("Ra1.6");
        assertThat(result.getSurfaceTreatment()).isEqualTo("ANODIZE");
        assertThat(result.getStructureFeatures()).isEqualTo("M6 THREAD");
        assertThat(result.getFieldSources()).containsEntry("partNo", "PDF_TEXT");
        assertThat(result.getFieldConfidences().get("partNo")).isEqualByComparingTo(BigDecimal.ONE);
        assertThat(result.getFieldEvidence().get("partNo").pageNumber()).isEqualTo(1);
        assertThat(result.getFieldEvidence().get("partNo").startOffset()).isGreaterThanOrEqualTo(0);
        assertThat(result.getFieldEvidence().get("partNo").endOffset())
                .isGreaterThan(result.getFieldEvidence().get("partNo").startOffset());
        assertThat(result.getFieldEvidence().get("partNo").matchedText()).isEqualTo("AX-100");
        assertThat(result.getFieldEvidence().get("drawingRevision").matchedText()).isEqualTo("B");
        assertThat(result.getConfidence()).isEqualByComparingTo("1.000000");
        assertThat(result.isRequiresConfirmation()).isFalse();
        assertThat(result.getPageCount()).isEqualTo(1);
    }

    @Test
    void recordsThePageContainingEachMatchedField() throws Exception {
        byte[] pdf = pdf("GENERAL NOTES", "PART NO: PAGE-2 MATERIAL: AL6061 10x20x30");
        SysFile file = new SysFile();
        file.setId("file-2");
        when(fileService.download("file-2")).thenReturn(new ByteArrayInputStream(pdf));

        DrawingAnalysisResult result = new PdfTextDrawingAnalysisProvider(fileService, ocrProvider)
                .analyze(new DrawingAnalysisInput(file, List.of()));

        assertThat(result.getFieldEvidence().get("partNo").pageNumber()).isEqualTo(2);
        assertThat(result.getFieldEvidence().get("materialCode").pageNumber()).isEqualTo(2);
        assertThat(result.getPageCount()).isEqualTo(2);
    }

    @Test
    void requiresConfirmationWhenPartNumberIsMissingEvenIfOtherKeyFieldsArePresent() throws Exception {
        byte[] pdf = pdf("TITLE: BRACKET MATERIAL: AL6061 100x50x20");
        SysFile file = new SysFile();
        file.setId("file-without-part-number");
        when(fileService.download("file-without-part-number")).thenReturn(new ByteArrayInputStream(pdf));

        DrawingAnalysisResult result = new PdfTextDrawingAnalysisProvider(fileService, ocrProvider)
                .analyze(new DrawingAnalysisInput(file, List.of()));

        assertThat(result.getPartNo()).isNull();
        assertThat(result.getPartName()).isEqualTo("BRACKET");
        assertThat(result.getMaterialCode()).isEqualTo("AL6061");
        assertThat(result.getDimensions()).isEqualTo("100x50x20");
        assertThat(result.isRequiresConfirmation()).isTrue();
    }

    @Test
    void supplementsMissingPartNumberFromOriginalFilename() throws Exception {
        byte[] pdf = pdf("TITLE: BRACKET MATERIAL: AL6061 100x50x20");
        SysFile file = new SysFile();
        file.setId("file-with-filename-part-number");
        file.setOriginalName("X20021459.pdf");
        when(fileService.download("file-with-filename-part-number"))
                .thenReturn(new ByteArrayInputStream(pdf));

        DrawingAnalysisResult result = new PdfTextDrawingAnalysisProvider(fileService, ocrProvider)
                .analyze(new DrawingAnalysisInput(file, List.of()));

        assertThat(result.getPartNo()).isEqualTo("X20021459");
        assertThat(result.getFieldSources()).containsEntry("partNo", "FILE_NAME");
        assertThat(result.getFieldConfidences().get("partNo")).isNull();
        assertThat(result.getFieldEvidence()).doesNotContainKey("partNo");
        assertThat(result.isRequiresConfirmation()).isFalse();
    }

    @Test
    void ignoresGenericOriginalFilenameAsPartNumber() throws Exception {
        byte[] pdf = pdf("TITLE: BRACKET MATERIAL: AL6061 100x50x20");
        SysFile file = new SysFile();
        file.setId("file-with-generic-filename");
        file.setOriginalName("drawing.pdf");
        when(fileService.download("file-with-generic-filename"))
                .thenReturn(new ByteArrayInputStream(pdf));

        DrawingAnalysisResult result = new PdfTextDrawingAnalysisProvider(fileService, ocrProvider)
                .analyze(new DrawingAnalysisInput(file, List.of()));

        assertThat(result.getPartNo()).isNull();
        assertThat(result.getFieldSources()).containsEntry("partNo", "NOT_FOUND");
        assertThat(result.isRequiresConfirmation()).isTrue();
    }

    @Test
    void runsOcrForMissingPartNumberEvenWhenThreeOtherKeyFieldsExist() throws Exception {
        byte[] pdf = pdf("TITLE: BRACKET MATERIAL: AL6061 100x50x20");
        byte[] previewBytes = new byte[] { 1, 2, 3 };
        SysFile file = new SysFile();
        file.setId("file-without-part-number");
        DrawingPreview preview = new DrawingPreview();
        preview.setPageNo(1);
        preview.setPreviewFileId("preview-1");
        when(fileService.download("file-without-part-number")).thenReturn(new ByteArrayInputStream(pdf));
        when(fileService.download("preview-1")).thenReturn(new ByteArrayInputStream(previewBytes));
        when(ocrProvider.status()).thenReturn(OcrRuntimeStatus.ready(
                "tesseract-cli-local", "1.0", "5.5.2", List.of("chi_sim", "eng")));
        when(ocrProvider.recognize(1, previewBytes))
                .thenReturn(OcrPageResult.success(1, "PART NO: OCR-001", 30));

        DrawingAnalysisResult result = new PdfTextDrawingAnalysisProvider(fileService, ocrProvider)
                .analyze(new DrawingAnalysisInput(file, List.of(preview)));

        assertThat(result.getPartNo()).isEqualTo("OCR-001");
        assertThat(result.getPartName()).isEqualTo("BRACKET");
        assertThat(result.getMaterialCode()).isEqualTo("AL6061");
        assertThat(result.getFieldSources()).containsEntry("partNo", "OCR");
        assertThat(result.isRequiresConfirmation()).isTrue();
    }

    @Test
    void supplementsMissingTextFieldsFromLocalOcrButStillRequiresConfirmation() throws Exception {
        byte[] pdf = pdf("GENERAL NOTES");
        byte[] previewBytes = new byte[] { 1, 2, 3 };
        SysFile file = new SysFile();
        file.setId("file-scan");
        DrawingPreview preview = new DrawingPreview();
        preview.setPageNo(1);
        preview.setPreviewFileId("preview-1");
        when(fileService.download("file-scan")).thenReturn(new ByteArrayInputStream(pdf));
        when(fileService.download("preview-1")).thenReturn(new ByteArrayInputStream(previewBytes));
        when(ocrProvider.status()).thenReturn(OcrRuntimeStatus.ready(
                "tesseract-cli-local", "1.0", "5.5.2", List.of("chi_sim", "eng")));
        when(ocrProvider.recognize(1, previewBytes)).thenReturn(OcrPageResult.success(1,
                "图号: X20011012\n零件名称: 连接板\n材料: 45钢\n100x50x20", 123));

        DrawingAnalysisResult result = new PdfTextDrawingAnalysisProvider(fileService, ocrProvider)
                .analyze(new DrawingAnalysisInput(file, List.of(preview)));

        assertThat(result.getPartNo()).isEqualTo("X20011012");
        assertThat(result.getPartName()).startsWith("连接板");
        assertThat(result.getMaterialCode()).startsWith("45钢");
        assertThat(result.getDimensions()).isEqualTo("100x50x20");
        assertThat(result.getFieldSources()).containsEntry("partNo", "OCR");
        assertThat(result.getFieldConfidences().get("partNo")).isNull();
        assertThat(result.getFieldEvidence().get("partNo").pageNumber()).isEqualTo(1);
        assertThat(result.getOcrPages()).singleElement().satisfies(page -> {
            assertThat(page.status()).isEqualTo("SUCCESS");
            assertThat(page.text()).contains("X20011012");
        });
        assertThat(result.getConfidence()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.isRequiresConfirmation()).isTrue();
    }

    @Test
    void keepsManualConfirmationPathWhenOcrRuntimeIsUnavailable() throws Exception {
        byte[] pdf = pdf("GENERAL NOTES");
        SysFile file = new SysFile();
        file.setId("file-scan");
        DrawingPreview preview = new DrawingPreview();
        preview.setPageNo(1);
        preview.setPreviewFileId("preview-1");
        when(fileService.download("file-scan")).thenReturn(new ByteArrayInputStream(pdf));
        when(ocrProvider.status()).thenReturn(OcrRuntimeStatus.notReady(
                "tesseract-cli-local", "1.0", "缺少语言包: chi_sim", List.of("chi_sim", "eng"),
                List.of("eng")));

        DrawingAnalysisResult result = new PdfTextDrawingAnalysisProvider(fileService, ocrProvider)
                .analyze(new DrawingAnalysisInput(file, List.of(preview)));

        assertThat(result.getOcrStatus().status()).isEqualTo("NOT_READY");
        assertThat(result.getOcrPages()).isEmpty();
        assertThat(result.isRequiresConfirmation()).isTrue();
    }

    private static byte[] pdf(String... pageTexts) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (String text : pageTexts) {
                PDPage page = new PDPage();
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    content.newLineAtOffset(72, 720);
                    content.showText(text);
                    content.endText();
                }
            }
            document.save(out);
            return out.toByteArray();
        }
    }
}
