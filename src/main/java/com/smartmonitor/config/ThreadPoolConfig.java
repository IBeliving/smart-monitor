package com.smartmonitor.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 线程池配置
 * 视频流处理、录像、截图等都需要独立线程
 */
@Configuration
@EnableAsync
public class ThreadPoolConfig {

    private static final Logger log = LoggerFactory.getLogger(ThreadPoolConfig.class);

    private final AppConfig appConfig;

    @Autowired
    public ThreadPoolConfig(AppConfig appConfig) {
        this.appConfig = appConfig;
    }

    /**
     * 通用异步任务线程池
     */
    @Bean(name = "taskExecutor")
    public ThreadPoolTaskExecutor taskExecutor() {
        AppConfig.ThreadPoolProps props = appConfig.getThreadPool();

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(props.getCoreSize());
        executor.setMaxPoolSize(props.getMaxSize());
        executor.setQueueCapacity(props.getQueueCapacity());
        executor.setKeepAliveSeconds(props.getKeepAlive());
        executor.setThreadNamePrefix("smart-task-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();

        log.info("通用任务线程池初始化: core={}, max={}, queue={}",
                props.getCoreSize(), props.getMaxSize(), props.getQueueCapacity());

        return executor;
    }

    /**
     * 视频流专用线程池
     * 每路摄像头占用一个线程，使用 CachedThreadPool 动态扩展
     */
    @Bean(name = "videoExecutor")
    public ExecutorService videoExecutor() {
        ExecutorService executor = Executors.newCachedThreadPool(r -> {
            Thread thread = new Thread(r);
            thread.setName("video-stream-" + thread.getId());
            thread.setDaemon(true);
            // 视频线程优先级稍高
            thread.setPriority(Thread.NORM_PRIORITY + 1);
            return thread;
        });

        log.info("视频流线程池初始化（CachedThreadPool）");
        return executor;
    }

    /**
     * 录像专用线程池
     */
    @Bean(name = "recordingExecutor")
    public ExecutorService recordingExecutor() {
        ExecutorService executor = Executors.newFixedThreadPool(
                Runtime.getRuntime().availableProcessors(),
                r -> {
                    Thread thread = new Thread(r);
                    thread.setName("recording-" + thread.getId());
                    thread.setDaemon(true);
                    return thread;
                });

        log.info("录像线程池初始化: size={}", Runtime.getRuntime().availableProcessors());
        return executor;
    }
}
