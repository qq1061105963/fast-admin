package cc.oofo.database.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.DataPermissionInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;

import cc.oofo.database.permission.DataScopeHandler;

/**
 * @author Sir丶雨轩
 * @since 2025/11/17
 */
@Configuration
@MapperScan("cc.oofo.**.mapper")
@ConditionalOnClass(value = { PaginationInnerInterceptor.class })
public class MyBatisConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 数据权限拦截器必须在分页之前(F1:RuoYi式机构数据范围,fail-open)
        interceptor.addInnerInterceptor(new DataPermissionInterceptor(new DataScopeHandler()));
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}
