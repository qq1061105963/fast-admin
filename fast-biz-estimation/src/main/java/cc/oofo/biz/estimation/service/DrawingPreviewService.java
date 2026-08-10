package cc.oofo.biz.estimation.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import cc.oofo.biz.estimation.entity.DrawingPreview;
import cc.oofo.biz.estimation.entity.QuoteTask;
import cc.oofo.biz.estimation.enums.QuoteAnalysisStatus;
import cc.oofo.biz.estimation.mapper.DrawingPreviewMapper;
import cc.oofo.biz.estimation.mapper.QuoteTaskMapper;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.service.SysFileService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DrawingPreviewService {
    public static final String PREVIEW_BIZ_TYPE = "machining_quote_preview";
    public static final int MAX_PAGE_COUNT = 50;
    private static final float TARGET_DPI = 150;
    private static final int MAX_IMAGE_DIMENSION = 5000;
    private static final long MAX_IMAGE_PIXELS = 16_000_000;
    private static final long MAX_PAGE_BYTES = 12L * 1024 * 1024;
    private static final long MAX_TOTAL_BYTES = 100L * 1024 * 1024;
    private static final ReentrantLock[] TASK_LOCKS = taskLocks();

    private final SysFileService fileService;
    private final DrawingPreviewMapper previewMapper;
    private final QuoteTaskMapper taskMapper;
    private final EstimationFileCleanupService fileCleanupService;

    public List<DrawingPreview> ensurePreviews(String taskId, String sourceFileId, int analysisGeneration) {
        ReentrantLock lock = taskLock(taskId);
        lock.lock();
        try {
            return ensurePreviewsLocked(taskId, sourceFileId, analysisGeneration);
        } finally {
            lock.unlock();
        }
    }

    private List<DrawingPreview> ensurePreviewsLocked(String taskId, String sourceFileId, int analysisGeneration) {
        List<DrawingPreview> existing = list(taskId, sourceFileId);
        if (isComplete(existing)) return existing;
        if (!existing.isEmpty()) clearTaskPreviews(taskId);
        requireCurrentAnalysis(taskId, sourceFileId, analysisGeneration);

        List<SysFile> uploadedFiles = new ArrayList<>();
        List<DrawingPreview> previews = new ArrayList<>();
        List<DrawingPreview> insertedPreviews = new ArrayList<>();
        try (InputStream input = fileService.download(sourceFileId)) {
            byte[] pdf = input.readAllBytes();
            try (PDDocument document = Loader.loadPDF(pdf)) {
                int pageCount = document.getNumberOfPages();
                if (pageCount == 0) throw new BizException("PDF没有可渲染页面");
                if (pageCount > MAX_PAGE_COUNT) {
                    throw new BizException("PDF页数不能超过" + MAX_PAGE_COUNT + "页");
                }
                PDFRenderer renderer = new PDFRenderer(document);
                long totalBytes = 0;
                for (int pageIndex = 0; pageIndex < pageCount; pageIndex++) {
                    float dpi = renderDpi(document.getPage(pageIndex).getCropBox(), pageIndex + 1);
                    BufferedImage image = renderer.renderImageWithDPI(pageIndex, dpi, ImageType.RGB);
                    try {
                        byte[] bytes = encodeJpeg(image);
                        if (bytes.length > MAX_PAGE_BYTES) {
                            throw new BizException("PDF第" + (pageIndex + 1) + "页预览超过12MB限制");
                        }
                        totalBytes += bytes.length;
                        if (totalBytes > MAX_TOTAL_BYTES) {
                            throw new BizException("PDF页面预览总大小超过100MB限制");
                        }
                        SysFile uploaded = fileService.upload(bytes,
                                "page-" + String.format("%03d", pageIndex + 1) + ".jpg",
                                "image/jpeg", PREVIEW_BIZ_TYPE, taskId);
                        uploadedFiles.add(uploaded);
                        previews.add(preview(taskId, sourceFileId, analysisGeneration, pageIndex + 1,
                                pageCount, uploaded, image.getWidth(), image.getHeight(), bytes.length));
                    } finally {
                        image.flush();
                    }
                }
            }
            requireCurrentAnalysis(taskId, sourceFileId, analysisGeneration);
            for (DrawingPreview preview : previews) {
                previewMapper.insert(preview);
                insertedPreviews.add(preview);
            }
            return previews;
        } catch (Exception e) {
            for (DrawingPreview preview : insertedPreviews) {
                if (preview.getId() != null) previewMapper.deleteById(preview.getId());
            }
            for (SysFile file : uploadedFiles) compensateUploadedFile(file.getId());
            throw e instanceof BizException be ? be : new BizException("PDF页面预览生成失败: " + e.getMessage());
        }
    }

    public List<DrawingPreview> list(String taskId, String sourceFileId) {
        if (taskId == null || sourceFileId == null) return List.of();
        return previewMapper.selectList(Wrappers.<DrawingPreview>lambdaQuery()
                .eq(DrawingPreview::getTaskId, taskId)
                .eq(DrawingPreview::getSourceFileId, sourceFileId)
                .orderByAsc(DrawingPreview::getPageNo));
    }

    public DrawingPreview requiredPage(String taskId, String sourceFileId, int pageNo) {
        DrawingPreview preview = previewMapper.selectOne(Wrappers.<DrawingPreview>lambdaQuery()
                .eq(DrawingPreview::getTaskId, taskId)
                .eq(DrawingPreview::getSourceFileId, sourceFileId)
                .eq(DrawingPreview::getPageNo, pageNo)
                .last("LIMIT 1"));
        if (preview == null) throw new BizException("图纸页面预览不存在");
        return preview;
    }

    public void clearTaskPreviews(String taskId) {
        ReentrantLock lock = taskLock(taskId);
        lock.lock();
        try {
            clearTaskPreviewsLocked(taskId);
        } finally {
            lock.unlock();
        }
    }

    private void clearTaskPreviewsLocked(String taskId) {
        List<DrawingPreview> previews = previewMapper.selectList(Wrappers.<DrawingPreview>lambdaQuery()
                .eq(DrawingPreview::getTaskId, taskId));
        if (previews.isEmpty()) return;
        previewMapper.delete(Wrappers.<DrawingPreview>lambdaQuery().eq(DrawingPreview::getTaskId, taskId));
        for (DrawingPreview preview : previews) {
            if (preview.getPreviewFileId() != null && fileService.getById(preview.getPreviewFileId()) != null) {
                fileCleanupService.deleteAfterCommit(preview.getPreviewFileId());
            }
        }
    }

    private void requireCurrentAnalysis(String taskId, String sourceFileId, int generation) {
        QuoteTask task = taskMapper.selectById(taskId);
        if (task == null || task.getAnalysisStatus() != QuoteAnalysisStatus.ANALYZING
                || task.getAnalysisGeneration() == null || task.getAnalysisGeneration() != generation
                || !sourceFileId.equals(task.getDrawingFileId())) {
            throw new BizException("图纸分析已取消、重试或图纸已替换");
        }
    }

    private static boolean isComplete(List<DrawingPreview> previews) {
        if (previews.isEmpty()) return false;
        List<DrawingPreview> sorted = previews.stream()
                .sorted(Comparator.comparing(DrawingPreview::getPageNo)).toList();
        Integer pageCount = sorted.getFirst().getPageCount();
        if (pageCount == null || pageCount != sorted.size()) return false;
        for (int index = 0; index < sorted.size(); index++) {
            DrawingPreview preview = sorted.get(index);
            if (preview.getPageNo() == null || preview.getPageNo() != index + 1
                    || !pageCount.equals(preview.getPageCount())) return false;
        }
        return true;
    }

    private static float renderDpi(PDRectangle page, int pageNo) {
        double widthPoints = page.getWidth();
        double heightPoints = page.getHeight();
        if (!Double.isFinite(widthPoints) || !Double.isFinite(heightPoints)
                || widthPoints <= 0 || heightPoints <= 0) {
            throw new BizException("PDF第" + pageNo + "页尺寸无效");
        }
        double dimensionDpi = MAX_IMAGE_DIMENSION * 72d / Math.max(widthPoints, heightPoints);
        double pixelDpi = Math.sqrt(MAX_IMAGE_PIXELS * 72d * 72d / (widthPoints * heightPoints));
        double dpi = Math.min(TARGET_DPI, Math.min(dimensionDpi, pixelDpi));
        if (!Double.isFinite(dpi) || dpi < 36) {
            throw new BizException("PDF第" + pageNo + "页尺寸过大，无法安全生成预览");
        }
        return (float) dpi;
    }

    private static byte[] encodeJpeg(BufferedImage image) throws Exception {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) throw new BizException("当前运行环境不支持JPEG编码");
        ImageWriter writer = writers.next();
        try (ByteArrayOutputStream output = new ByteArrayOutputStream();
                ImageOutputStream imageOutput = ImageIO.createImageOutputStream(output)) {
            writer.setOutput(imageOutput);
            ImageWriteParam params = writer.getDefaultWriteParam();
            if (params.canWriteCompressed()) {
                params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                params.setCompressionQuality(0.9f);
            }
            writer.write(null, new IIOImage(image, null, null), params);
            imageOutput.flush();
            return output.toByteArray();
        } finally {
            writer.dispose();
        }
    }

    private static DrawingPreview preview(String taskId, String sourceFileId, int generation,
            int pageNo, int pageCount, SysFile file, int width, int height, long size) {
        DrawingPreview preview = new DrawingPreview();
        preview.setTaskId(taskId);
        preview.setSourceFileId(sourceFileId);
        preview.setAnalysisGeneration(generation);
        preview.setPageNo(pageNo);
        preview.setPageCount(pageCount);
        preview.setPreviewFileId(file.getId());
        preview.setWidth(width);
        preview.setHeight(height);
        preview.setSize(size);
        return preview;
    }

    private void compensateUploadedFile(String fileId) {
        // 记录可能随外层事务回滚，本次刚上传的物理对象必须在失败路径立即补偿删除。
        if (fileId != null && fileService.getById(fileId) != null) fileService.del(fileId);
    }

    private static ReentrantLock taskLock(String taskId) {
        return TASK_LOCKS[Math.floorMod(taskId == null ? 0 : taskId.hashCode(), TASK_LOCKS.length)];
    }

    private static ReentrantLock[] taskLocks() {
        ReentrantLock[] locks = new ReentrantLock[64];
        for (int index = 0; index < locks.length; index++) locks[index] = new ReentrantLock();
        return locks;
    }
}
