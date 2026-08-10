package cc.oofo.biz.estimation.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import cc.oofo.system.file.service.SysFileService;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class EstimationFileCleanupService {
    private final SysFileService fileService;
    private final TransactionTemplate requiresNewTransaction;

    public EstimationFileCleanupService(SysFileService fileService,
            PlatformTransactionManager transactionManager) {
        this.fileService = fileService;
        requiresNewTransaction = new TransactionTemplate(transactionManager);
        requiresNewTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void deleteAfterCommit(String fileId) {
        if (fileId == null || fileId.isBlank()) return;
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            deleteImmediately(fileId);
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("当前事务未启用同步，无法安全清理文件");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    deleteInNewTransaction(fileId);
                } catch (RuntimeException exception) {
                    log.warn("事务提交后清理工时测算文件失败，fileId={}", fileId, exception);
                }
            }
        });
    }

    void deleteInNewTransaction(String fileId) {
        if (fileId == null || fileId.isBlank()) return;
        requiresNewTransaction.executeWithoutResult(status -> fileService.del(fileId));
    }

    private void deleteImmediately(String fileId) {
        try {
            fileService.del(fileId);
        } catch (RuntimeException exception) {
            log.warn("清理工时测算文件失败，fileId={}", fileId, exception);
            throw exception;
        }
    }
}
