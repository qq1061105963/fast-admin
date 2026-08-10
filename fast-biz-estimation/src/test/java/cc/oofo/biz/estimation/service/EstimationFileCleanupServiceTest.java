package cc.oofo.biz.estimation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import cc.oofo.system.file.service.SysFileService;

@ExtendWith(MockitoExtension.class)
class EstimationFileCleanupServiceTest {
    @Mock private SysFileService fileService;
    @Mock private PlatformTransactionManager transactionManager;

    private EstimationFileCleanupService service;

    @BeforeEach
    void setUp() {
        clearTransactionContext();
        service = new EstimationFileCleanupService(fileService, transactionManager);
    }

    @AfterEach
    void tearDown() {
        clearTransactionContext();
    }

    @Test
    void doesNotDeleteBeforeTheOuterTransactionCommits() {
        beginTransactionSynchronization();

        service.deleteAfterCommit("file-1");

        verifyNoInteractions(fileService, transactionManager);
    }

    @Test
    void deletesThroughARequiresNewTransactionAfterCommit() {
        TransactionStatus status = mock(TransactionStatus.class);
        when(transactionManager.getTransaction(any(TransactionDefinition.class))).thenReturn(status);
        beginTransactionSynchronization();
        service.deleteAfterCommit("file-1");

        synchronizations().forEach(TransactionSynchronization::afterCommit);

        verify(fileService).del("file-1");
        verify(transactionManager).commit(status);
        ArgumentCaptor<TransactionDefinition> definitionCaptor =
                ArgumentCaptor.forClass(TransactionDefinition.class);
        verify(transactionManager).getTransaction(definitionCaptor.capture());
        assertThat(definitionCaptor.getValue().getPropagationBehavior())
                .isEqualTo(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Test
    void doesNotDeleteWhenTheOuterTransactionRollsBack() {
        beginTransactionSynchronization();
        service.deleteAfterCommit("file-1");

        synchronizations().forEach(synchronization ->
                synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verifyNoInteractions(fileService, transactionManager);
    }

    @Test
    void deletesImmediatelyWithoutATransaction() {
        service.deleteAfterCommit("file-1");

        verify(fileService).del("file-1");
        verifyNoInteractions(transactionManager);
    }

    private static void beginTransactionSynchronization() {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.initSynchronization();
    }

    private static List<TransactionSynchronization> synchronizations() {
        return TransactionSynchronizationManager.getSynchronizations();
    }

    private static void clearTransactionContext() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }
}
