package cc.oofo.system.file.service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.github.ksuid.Ksuid;

import cc.oofo.framework.core.service.BaseService;
import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.entity.SysFileConfig;
import cc.oofo.system.file.entity.dto.SysFileListDto;
import cc.oofo.system.file.entity.query.SysFileQuery;
import cc.oofo.system.file.spi.FileReferenceChecker;
import cc.oofo.system.file.storage.FileMeta;
import cc.oofo.system.file.storage.FileStorageFactory;
import cc.oofo.system.file.storage.StorageType;
import cc.oofo.system.file.storage.UploadResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 文件服务
 *
 * @author Sir丶雨轩
 */
@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class SysFileService extends BaseService<SysFile> {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private final FileStorageFactory storageFactory;
    private final SysFileConfigService configService;
    private final ObjectProvider<FileReferenceChecker> referenceCheckers;

    public IPage<SysFileListDto> page(SysFileQuery query, Set<String> protectedBizTypes) {
        var wrapper = query.getQueryWrapper();
        if (protectedBizTypes != null && !protectedBizTypes.isEmpty()) {
            wrapper.and(scope -> scope.isNull("biz_type").or().notIn("biz_type", protectedBizTypes));
        }
        wrapper.select("id", "original_name", "size", "content_type", "ext", "hash", "storage_type",
                "biz_type", "created_by", "created_at");
        wrapper.orderByDesc("created_at");
        return page(query.getMPPage(), wrapper).convert(SysFileListDto::from);
    }

    public SysFile upload(MultipartFile file, String bizType, String bizId) {
        if (file == null || file.isEmpty()) {
            throw new BizException("文件不能为空");
        }
        String originalName = file.getOriginalFilename() == null ? "unknown" : file.getOriginalFilename();
        String ext = extractExt(originalName);
        SysFileConfig active = storageFactory.currentEntity();
        FileMeta meta = FileMeta.builder()
                .originalName(originalName)
                .storageKey(buildStorageKey(ext))
                .size(file.getSize())
                .contentType(file.getContentType())
                .build();

        MessageDigest digest = sha256Digest();
        UploadResult result;
        try {
            try (InputStream raw = file.getInputStream();
                    DigestInputStream in = new DigestInputStream(raw, digest)) {
                result = storageFactory.upload(in, meta);
            }
        } catch (Exception e) {
            throw e instanceof BizException be ? be : new BizException("上传失败: " + e.getMessage());
        }
        return saveUploadedFile(active, result, originalName, file.getSize(), file.getContentType(), ext,
                HexFormat.of().formatHex(digest.digest()), bizType, bizId);
    }

    public SysFile upload(byte[] bytes, String originalName, String contentType,
            String bizType, String bizId) {
        if (bytes == null || bytes.length == 0) {
            throw new BizException("文件不能为空");
        }
        if (originalName == null || originalName.isBlank()) {
            originalName = "unknown";
        }

        String ext = extractExt(originalName);
        String storageKey = buildStorageKey(ext);
        String hash = sha256(bytes);

        SysFileConfig active = storageFactory.currentEntity();
        FileMeta meta = FileMeta.builder()
                .originalName(originalName)
                .storageKey(storageKey)
                .size((long) bytes.length)
                .contentType(contentType)
                .build();

        UploadResult result;
        try (InputStream in = new ByteArrayInputStream(bytes)) {
            result = storageFactory.upload(in, meta);
        } catch (Exception e) {
            throw e instanceof BizException be ? be : new BizException("上传失败: " + e.getMessage());
        }

        return saveUploadedFile(active, result, originalName, bytes.length, contentType, ext, hash,
                bizType, bizId);
    }

    private SysFile saveUploadedFile(SysFileConfig active, UploadResult result, String originalName,
            long size, String contentType, String ext, String hash, String bizType, String bizId) {
        SysFile entity = new SysFile();
        entity.setOriginalName(originalName);
        entity.setStorageKey(result.getStorageKey());
        entity.setUrl(result.getUrl());
        entity.setSize(size);
        entity.setContentType(contentType);
        entity.setExt(ext);
        entity.setHash(hash);
        entity.setStorageType(active.getType());
        entity.setConfigId(active.getId());
        entity.setBizType(bizType);
        entity.setBizId(bizId);
        try {
            if (!save(entity)) {
                throw new BizException("保存文件记录失败");
            }
            scheduleRollbackCompensation(active, result.getStorageKey());
            return entity;
        } catch (RuntimeException e) {
            compensateUploadedObject(active, result.getStorageKey(), e);
            throw e;
        }
    }

    public InputStream download(String id) {
        SysFile f = getById(id);
        if (f == null) {
            throw new BizException("文件不存在");
        }
        SysFileConfig cfg = configService.getByIdOrThrow(f.getConfigId());
        var storage = storageFactory.get(StorageType.valueOf(cfg.getType()));
        return storage.download(storageFactory.parseConfig(StorageType.valueOf(cfg.getType()), cfg.getConfig()),
                f.getStorageKey());
    }

    public void del(String id) {
        SysFile f = getById(id);
        if (f == null) {
            throw new BizException("文件不存在");
        }
        // 被其它模块（如 AI 知识库）引用的文件禁止删除，需先解除引用
        for (FileReferenceChecker checker : referenceCheckers) {
            Optional<String> reason = checker.checkReference(f);
            if (reason.isPresent()) {
                throw new BizException(reason.get());
            }
        }
        // 先删存储后台再删数据库；物理删除失败时保留数据库记录，供后续重试。
        SysFileConfig cfg = configService.getById(f.getConfigId());
        if (cfg == null) {
            throw new BizException("文件物理删除失败：存储配置不存在");
        }
        try {
            StorageType type = StorageType.valueOf(cfg.getType());
            var storage = storageFactory.get(type);
            storage.delete(storageFactory.parseConfig(type, cfg.getConfig()), f.getStorageKey());
        } catch (Exception e) {
            BizException failure = new BizException("文件物理删除失败，请稍后重试: " + e.getMessage());
            failure.initCause(e);
            throw failure;
        }
        removeById(id);
    }

    // ---------- helpers ----------

    private void compensateUploadedObject(SysFileConfig config, String storageKey,
            RuntimeException saveFailure) {
        try {
            StorageType type = StorageType.valueOf(config.getType());
            var storage = storageFactory.get(type);
            storage.delete(storageFactory.parseConfig(type, config.getConfig()), storageKey);
        } catch (Exception cleanupFailure) {
            if (cleanupFailure != saveFailure) {
                saveFailure.addSuppressed(cleanupFailure);
            }
            log.error("保存文件记录失败后的存储对象补偿删除失败，storageKey={}", storageKey, cleanupFailure);
        }
    }

    private void scheduleRollbackCompensation(SysFileConfig config, String storageKey) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) return;
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("当前事务未启用同步，无法保护上传文件一致性");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != TransactionSynchronization.STATUS_ROLLED_BACK) return;
                try {
                    StorageType type = StorageType.valueOf(config.getType());
                    var storage = storageFactory.get(type);
                    storage.delete(storageFactory.parseConfig(type, config.getConfig()), storageKey);
                } catch (Exception cleanupFailure) {
                    log.error("数据库事务回滚后的上传对象补偿删除失败，storageKey={}", storageKey, cleanupFailure);
                }
            }
        });
    }

    private MessageDigest sha256Digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private String buildStorageKey(String ext) {
        String date = LocalDate.now().format(DATE_FMT);
        String name = Ksuid.newKsuid().toString();
        return StringUtils.hasText(ext) ? date + "/" + name + "." + ext : date + "/" + name;
    }

    private String extractExt(String name) {
        int idx = name.lastIndexOf('.');
        if (idx < 0 || idx == name.length() - 1) {
            return "";
        }
        String ext = name.substring(idx + 1).toLowerCase();
        return ext.length() > 16 ? "" : ext;
    }

    private String sha256(byte[] bytes) {
        return HexFormat.of().formatHex(sha256Digest().digest(bytes));
    }

}
