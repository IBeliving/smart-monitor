package com.smartmonitor.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.BeanInitializationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.stream.Collectors;

/**
 * 数据源配置
 *
 * 1. 创建数据目录
 * 2. 执行建表脚本
 *
 * @author i_believe
 * @date 2026/05/18 21:58
 */
@Configuration
public class DataSourceConfig {

    private static final Logger log = LoggerFactory.getLogger(DataSourceConfig.class);

    @Autowired
    private AppConfig appConfig;

    /**
     * 先创建原始 DataSource
     */
    @Bean
    @Primary
    public DataSource dataSource(
            @Value("${spring.datasource.url}") String url,
            @Value("${spring.datasource.driver-class-name}") String driverClass) {

        // 1. 创建目录
        createDataDirectories();

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setDriverClassName(driverClass);

        HikariDataSource ds = new HikariDataSource(config);

        // HikariPool 刚启动后，立即执行初始化
        initDatabase(ds);

        return ds;
    }

    private void initDatabase(DataSource dataSource) {
        log.info(">>> DataSource Bean 初始化完成，立即执行数据库初始化");

        // 2. 执行 Schema
        try {
            executeSchemaScript(dataSource);
        } catch (Exception e) {
            throw new RuntimeException("Schema 初始化失败", e);
        }
    }

    /**
     * 创建数据目录
     */
    private void createDataDirectories() {
        String dataDir = appConfig.getDataDir();
        File dir = new File(dataDir);
        if (!dir.exists() && dir.mkdirs()) {
            log.info("数据目录已创建: {}", dataDir);
        }

        // 创建子目录
        String[] subDirs = {"recordings", "snapshots", "logs"};
        for (String subDir : subDirs) {
            File subDirFile = new File(dataDir, subDir);
            if (!subDirFile.exists() && subDirFile.mkdirs()) {
                log.info("子目录已创建: {}", subDirFile.getAbsolutePath());
            }
        }
    }

    /**
     * 执行建表脚本
     */
    private void executeSchemaScript(DataSource dataSource) throws Exception {
        log.info("执行建表脚本...");

        ClassPathResource resource = new ClassPathResource("sql/schema.sql");
        if (!resource.exists()) {
            log.warn("建表脚本不存在: {}", "sql/schema.sql");
            return;
        }

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {

            String script = reader.lines().collect(Collectors.joining("\n"));

            // 分割 SQL 语句（按分号）
            String[] statements = script.split(";");
            for (String statement : statements) {
                statement = statement.trim();
                if (!statement.isEmpty()) {
                    stmt.execute(statement);
                }
            }

            log.info("建表脚本执行完成");
        }
    }
}
