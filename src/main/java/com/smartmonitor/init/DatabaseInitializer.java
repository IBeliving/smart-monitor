package com.smartmonitor.init;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartmonitor.common.Constants;
import com.smartmonitor.config.AppConfig;
import com.smartmonitor.entity.SysRole;
import com.smartmonitor.entity.SysUser;
import com.smartmonitor.entity.SysUserRole;
import com.smartmonitor.mapper.SysRoleMapper;
import com.smartmonitor.mapper.SysUserMapper;
import com.smartmonitor.mapper.SysUserRoleMapper;
import com.smartmonitor.util.PasswordUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;
import java.time.format.DateTimeFormatter;
import java.util.stream.Collectors;

/**
 * 数据库初始化器
 * 应用启动时自动执行：
 * 1. 创建数据目录
 * 2. 执行建表脚本
 * 3. 初始化管理员账户
 */
@Component
@Order(1)
public class DatabaseInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);

    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DataSource dataSource;
    private final AppConfig appConfig;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;

    @Autowired
    public DatabaseInitializer(DataSource dataSource,
                               AppConfig appConfig,
                               SysUserMapper userMapper,
                               SysRoleMapper roleMapper,
                               SysUserRoleMapper userRoleMapper) {
        this.dataSource = dataSource;
        this.appConfig = appConfig;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
    }

    @Override
    public void run(String... args) throws Exception {
        log.info("开始数据库初始化...");

        // 1. 创建数据目录
        createDataDirectories();

        // 2. 执行建表脚本
        executeSchemaScript();

        // 3. 初始化管理员账户
        initAdminAccount();

        log.info("数据库初始化完成");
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
    private void executeSchemaScript() throws Exception {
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

    /**
     * 初始化管理员账户
     */
    private void initAdminAccount() {
        log.info("初始化管理员账户...");

        // 检查管理员是否已存在
        SysUser admin = userMapper.selectOne(
                new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getUsername, Constants.DEFAULT_ADMIN_USERNAME));

        if (admin != null) {
            log.info("管理员账户已存在，跳过初始化");
            return;
        }

        // 获取管理员角色
        SysRole adminRole = roleMapper.selectOne(
                new LambdaQueryWrapper<SysRole>()
                        .eq(SysRole::getRoleCode, Constants.ROLE_ADMIN));

        if (adminRole == null) {
            log.error("管理员角色不存在，无法初始化管理员账户");
            return;
        }

        // 创建管理员用户
        SysUser newAdmin = new SysUser();
        newAdmin.setUsername(Constants.DEFAULT_ADMIN_USERNAME);
        // 密码加密
        newAdmin.setPassword(PasswordUtil.encrypt(Constants.DEFAULT_ADMIN_PASSWORD));
        newAdmin.setNickname("系统管理员");
        newAdmin.setStatus(1);
        newAdmin.setRemark("系统默认管理员账户");

        // 保存用户
        userMapper.insert(newAdmin);

        // 关联角色
        SysUserRole userRole = new SysUserRole(newAdmin.getId(), adminRole.getId());
        userRoleMapper.insert(userRole);

        log.info("管理员账户初始化完成: {}", Constants.DEFAULT_ADMIN_USERNAME);
        log.info("默认密码: {}", Constants.DEFAULT_ADMIN_PASSWORD);
    }
}
