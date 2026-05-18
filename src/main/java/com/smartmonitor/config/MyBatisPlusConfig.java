package com.smartmonitor.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.apache.ibatis.reflection.MetaObject;
import org.mybatis.spring.annotation.MapperScan;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * MyBatis-Plus 配置
 */
@Configuration
@MapperScan("com.smartmonitor.mapper")
public class MyBatisPlusConfig {

    private static final Logger log = LoggerFactory.getLogger(MyBatisPlusConfig.class);

    private static final DateTimeFormatter SQLITE_DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 分页插件
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // SQLite 分页
        PaginationInnerInterceptor paginationInterceptor =
                new PaginationInnerInterceptor(DbType.SQLITE);
        paginationInterceptor.setMaxLimit(500L);

        interceptor.addInnerInterceptor(paginationInterceptor);

        log.info("MyBatis-Plus 分页插件已配置 (SQLite)");
        return interceptor;
    }

    /**
     * 自动填充处理器
     * 自动填充 created_at / updated_at 字段
     */
    @Bean
    public MetaObjectHandler metaObjectHandler() {
        return new MetaObjectHandler() {

            @Override
            public void insertFill(MetaObject metaObject) {
                String now = LocalDateTime.now().format(SQLITE_DATETIME_FMT);
                this.strictInsertFill(metaObject, "createdAt", String.class, now);
                this.strictInsertFill(metaObject, "updatedAt", String.class, now);
            }

            @Override
            public void updateFill(MetaObject metaObject) {
                String now = LocalDateTime.now().format(SQLITE_DATETIME_FMT);
                this.strictUpdateFill(metaObject, "updatedAt", String.class, now);
            }
        };
    }
}
