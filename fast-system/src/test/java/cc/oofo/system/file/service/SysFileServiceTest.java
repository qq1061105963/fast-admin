package cc.oofo.system.file.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import cc.oofo.framework.exception.BizException;
import cc.oofo.system.file.entity.SysFile;
import cc.oofo.system.file.entity.SysFileConfig;
import cc.oofo.system.file.entity.dto.SysFileListDto;
import cc.oofo.system.file.entity.query.SysFileQuery;
import cc.oofo.system.file.spi.FileReferenceChecker;
import cc.oofo.system.file.storage.FileMeta;
import cc.oofo.system.file.storage.FileStorage;
import cc.oofo.system.file.storage.FileStorageFactory;
import cc.oofo.system.file.storage.StorageType;
import cc.oofo.system.file.storage.UploadResult;
import cc.oofo.system.file.storage.config.StorageConfig;

@ExtendWith(MockitoExtension.class)
class SysFileServiceTest {

    @Mock
    private FileStorageFactory storageFactory;
    @Mock
    private SysFileConfigService configService;
    @Mock
    private ObjectProvider<FileReferenceChecker> referenceCheckers;
    @Mock
    private FileStorage storage;
    @Mock
    private StorageConfig storageConfig;
    @Mock
    private BaseMapper<SysFile> fileMapper;

    private SysFileService service;

    @BeforeEach
    void setUp() {
        clearTransactionContext();
        service = spy(new SysFileService(storageFactory, configService, referenceCheckers));
        ReflectionTestUtils.setField(service, "baseMapper", fileMapper);
        lenient().when(referenceCheckers.iterator()).thenReturn(Collections.emptyIterator());
    }

    @AfterEach
    void tearDown() {
        clearTransactionContext();
    }

    @Test
    void filePageExcludesProtectedBusinessTypesButKeepsNullBusinessType() {
        SysFile file = new SysFile();
        file.setId("file-1");
        file.setOriginalName("public.txt");
        file.setStorageKey("private/public.txt");
        file.setUrl("/files/private/public.txt");
        file.setBizId("secret-biz-id");
        when(fileMapper.selectPage(
                org.mockito.ArgumentMatchers.<Page<SysFile>>any(),
                org.mockito.ArgumentMatchers.<Wrapper<SysFile>>any())).thenAnswer(invocation -> {
            Page<SysFile> page = invocation.getArgument(0);
            page.setRecords(List.of(file));
            page.setTotal(1);
            return page;
        });
        SysFileQuery query = new SysFileQuery();

        IPage<SysFileListDto> result = service.page(query, Set.of("machining_quote_drawing"));

        QueryWrapper<SysFile> wrapper = query.getQueryWrapper();
        String sql = wrapper.getSqlSegment().toLowerCase(Locale.ROOT).replaceAll("[`\\s]", "");
        assertThat(sql).contains("(biz_typeisnullorbiz_typenotin");
        assertThat(wrapper.getParamNameValuePairs()).containsValue("machining_quote_drawing");
        assertThat(wrapper.getSqlSelect()).contains("biz_type").doesNotContain("storage_key", "url", "biz_id");
        assertThat(result.getRecords()).singleElement().satisfies(item -> {
            assertThat(item.getId()).isEqualTo("file-1");
            assertThat(item.getOriginalName()).isEqualTo("public.txt");
        });
    }

    @Test
    void keepsDatabaseRecordWhenPhysicalDeleteFails() {
        SysFile file = storedFile();
        SysFileConfig config = localConfig();
        BizException storageFailure = new BizException("磁盘不可写");
        doReturn(file).when(service).getById("file-1");
        when(configService.getById("config-1")).thenReturn(config);
        when(storageFactory.get(StorageType.LOCAL)).thenReturn(storage);
        when(storageFactory.parseConfig(StorageType.LOCAL, "{}"))
                .thenReturn(storageConfig);
        doThrow(storageFailure).when(storage).delete(storageConfig, "private/file.pdf");

        Throwable thrown = catchThrowable(() -> service.del("file-1"));

        assertThat(thrown)
                .isInstanceOf(BizException.class)
                .hasMessageContaining("物理删除失败")
                .hasCause(storageFailure);
        verify(service, never()).removeById("file-1");
    }

    @Test
    void preservesSaveFailureAndExposesCompensationFailure() {
        SysFileConfig config = localConfig();
        UploadResult uploaded = UploadResult.builder()
                .storageKey("private/file.pdf")
                .url("/files/private/file.pdf")
                .build();
        RuntimeException saveFailure = new IllegalStateException("数据库不可用");
        BizException cleanupFailure = new BizException("存储清理失败");
        when(storageFactory.currentEntity()).thenReturn(config);
        when(storageFactory.upload(any(InputStream.class), any(FileMeta.class)))
                .thenReturn(uploaded);
        doThrow(saveFailure).when(service).save(any(SysFile.class));
        when(storageFactory.get(StorageType.LOCAL)).thenReturn(storage);
        when(storageFactory.parseConfig(StorageType.LOCAL, "{}"))
                .thenReturn(storageConfig);
        doThrow(cleanupFailure).when(storage).delete(storageConfig, "private/file.pdf");

        Throwable thrown = catchThrowable(() -> service.upload(
                new byte[] { 1, 2, 3 }, "drawing.pdf", "application/pdf", "quote", "task-1"));

        assertThat(thrown).isSameAs(saveFailure);
        assertThat(thrown.getSuppressed()).containsExactly(cleanupFailure);
        verify(storage).delete(storageConfig, "private/file.pdf");
    }

    @Test
    void removesUploadedObjectOnlyAfterTheDatabaseTransactionRollsBack() {
        prepareSuccessfulUpload();
        beginTransactionSynchronization();

        service.upload(new byte[] { 1, 2, 3 }, "drawing.pdf", "application/pdf", "quote", "task-1");

        verify(storage, never()).delete(storageConfig, "private/file.pdf");
        TransactionSynchronizationManager.getSynchronizations().forEach(synchronization ->
                synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        verify(storage).delete(storageConfig, "private/file.pdf");
    }

    @Test
    void keepsUploadedObjectAfterTheDatabaseTransactionCommits() {
        prepareSuccessfulUpload();
        beginTransactionSynchronization();

        service.upload(new byte[] { 1, 2, 3 }, "drawing.pdf", "application/pdf", "quote", "task-1");
        TransactionSynchronizationManager.getSynchronizations().forEach(synchronization ->
                synchronization.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));

        verify(storage, never()).delete(storageConfig, "private/file.pdf");
    }

    @Test
    void compensatesUploadedObjectOnlyOnceWhenTransactionSynchronizationIsUnavailable() {
        prepareSuccessfulUpload();
        TransactionSynchronizationManager.setActualTransactionActive(true);

        Throwable thrown = catchThrowable(() -> service.upload(
                new byte[] { 1, 2, 3 }, "drawing.pdf", "application/pdf", "quote", "task-1"));

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("事务未启用同步");
        verify(storage).delete(storageConfig, "private/file.pdf");
    }

    private void prepareSuccessfulUpload() {
        SysFileConfig config = localConfig();
        UploadResult uploaded = UploadResult.builder()
                .storageKey("private/file.pdf")
                .url("/files/private/file.pdf")
                .build();
        when(storageFactory.currentEntity()).thenReturn(config);
        when(storageFactory.upload(any(InputStream.class), any(FileMeta.class))).thenReturn(uploaded);
        doReturn(true).when(service).save(any(SysFile.class));
        lenient().when(storageFactory.get(StorageType.LOCAL)).thenReturn(storage);
        lenient().when(storageFactory.parseConfig(StorageType.LOCAL, "{}")).thenReturn(storageConfig);
    }

    private static void beginTransactionSynchronization() {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.initSynchronization();
    }

    private static void clearTransactionContext() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    private SysFile storedFile() {
        SysFile file = new SysFile();
        file.setId("file-1");
        file.setConfigId("config-1");
        file.setStorageKey("private/file.pdf");
        return file;
    }

    private SysFileConfig localConfig() {
        SysFileConfig config = new SysFileConfig();
        config.setId("config-1");
        config.setType(StorageType.LOCAL.name());
        config.setConfig("{}");
        return config;
    }
}
