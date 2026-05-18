package com.smartmonitor.config;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.config.SaTokenConfig;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.model.SaRequest;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.context.model.SaStorage;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;

/**
 * Sa-Token 配置
 * 桌面应用模式：使用内存存储，无需Redis
 */
@Configuration
public class SaTokenConfiguration {

    private static final Logger log = LoggerFactory.getLogger(SaTokenConfiguration.class);

    /**
     * 桌面应用的SaTokenContext实现
     */
    private static class DesktopSaTokenContext implements SaTokenContext {

        private final ThreadLocal<SaStorage> storageThreadLocal = ThreadLocal.withInitial(() -> new SaStorage() {
            private final java.util.Map<String, Object> map = new java.util.HashMap<>();

            @Override
            public Object get(String key) {
                return map.get(key);
            }

            @Override
            public SaStorage set(String key, Object value) {
                map.put(key, value);
                return this;
            }

            @Override
            public SaStorage delete(String key) {
                map.remove(key);
                return this;
            }

            @Override
            public Object getSource() {
                return map;
            }
        });

        @Override
        public SaRequest getRequest() {
            return new SaRequest() {
                @Override
                public String getHeader(String s) {
                    return null;
                }

                @Override
                public String getParam(String s) {
                    return null;
                }

                @Override
                public List<String> getParamNames() {
                    return List.of();
                }

                @Override
                public String getCookieValue(String s) {
                    return null;
                }

                @Override
                public String getRequestPath() {
                    return "/desktop";
                }

                @Override
                public String getMethod() {
                    return "GET";
                }

                @Override
                public Object getSource() {
                    return null;
                }

                @Override
                public Object forward(String s) {
                    return null;
                }

                @Override
                public String getUrl() {
                    return "http://localhost/desktop";
                }

                @Override
                public Map<String, String> getParamMap() {
                    return new java.util.HashMap<>();
                }
            };
        }

        @Override
        public SaResponse getResponse() {
            return new SaResponse() {
                @Override
                public SaResponse setHeader(String s, String s1) {
                    return this;
                }

                @Override
                public SaResponse addHeader(String s, String s1) {
                    return this;
                }

                @Override
                public Object getSource() {
                    return null;
                }

                @Override
                public Object redirect(String s) {
                    return null;
                }

                @Override
                public SaResponse setStatus(int i) {
                    return this;
                }
            };
        }

        @Override
        public SaStorage getStorage() {
            return storageThreadLocal.get();
        }

        @Override
        public boolean matchPath(String s, String s1) {
            return false;
        }
    }

    /**
     * Sa-Token 配置
     */
    @Bean
    public SaTokenConfig getSaTokenConfigBean() {
        SaTokenConfig config = new SaTokenConfig();

        // Token名称
        config.setTokenName("smart-monitor-token");

        // Token有效期（秒）：-1 表示永久有效（桌面应用适合）
        config.setTimeout(-1);

        // 多端登录：同一账号最大同时在线数，-1 不限制
        config.setMaxLoginCount(-1);

        // 是否允许同一账号并发登录
        config.setIsConcurrent(false);

        // 在多人登录同一账号时，是否共用一个token
        config.setIsShare(true);

        // Token前缀
        config.setTokenPrefix("Bearer");

        // 日志
        log.info("Sa-Token 配置完成 (桌面应用模式，内存存储)");

        return config;
    }

    /**
     * Sa-Token 初始化
     * 将配置注入Sa-Token管理器
     */
    @PostConstruct
    public void initSaToken() {
        // 设置桌面应用的上下文处理器
        SaManager.setSaTokenContext(new DesktopSaTokenContext());
        log.info("Sa-Token 初始化完成");
    }
}