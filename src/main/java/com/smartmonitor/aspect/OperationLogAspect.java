package com.smartmonitor.aspect;

import com.google.gson.Gson;
import com.smartmonitor.annotation.OpLog;
import com.smartmonitor.common.SessionContext;
import com.smartmonitor.entity.SysOperationLog;
import com.smartmonitor.mapper.SysOperationLogMapper;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 操作日志AOP切面
 * 自动拦截标注了 @OpLog 注解的方法，记录操作日志
 */
@Aspect
@Component
public class OperationLogAspect {

    private static final Logger log = LoggerFactory.getLogger(OperationLogAspect.class);
    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Gson GSON = new Gson();

    private final SysOperationLogMapper logMapper;
    private final SessionContext sessionContext;

    @Autowired
    public OperationLogAspect(SysOperationLogMapper logMapper,
                              SessionContext sessionContext) {
        this.logMapper = logMapper;
        this.sessionContext = sessionContext;
    }

    @Pointcut("@annotation(com.smartmonitor.annotation.OpLog)")
    public void logPointcut() {}

    @Around("logPointcut()")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        long startTime = System.currentTimeMillis();

        // 获取注解
        MethodSignature signature = (MethodSignature) point.getSignature();
        OpLog opLog = signature.getMethod().getAnnotation(OpLog.class);

        // 构建日志对象
        SysOperationLog operationLog = new SysOperationLog();
        operationLog.setLogType(opLog.type());
        operationLog.setModule(opLog.module());
        operationLog.setAction(opLog.action());
        operationLog.setDescription(opLog.description());

        // 当前用户
        if (sessionContext.isLoggedIn()) {
            operationLog.setUserId(sessionContext.getCurrentUserId());
            operationLog.setUsername(sessionContext.getCurrentUsername());
        } else {
            operationLog.setUsername("SYSTEM");
        }

        // 请求参数
        try {
            Object[] args = point.getArgs();
            if (args != null && args.length > 0) {
                String params = GSON.toJson(args);
                // 截断过长参数
                if (params.length() > 2000) {
                    params = params.substring(0, 2000) + "...";
                }
                operationLog.setRequestParams(params);
            }
        } catch (Exception e) {
            operationLog.setRequestParams("[序列化失败]");
        }

        operationLog.setIpAddress("localhost");

        Object result = null;
        try {
            result = point.proceed();

            operationLog.setResultStatus(1);
            operationLog.setResultMessage("成功");

        } catch (Throwable throwable) {
            operationLog.setResultStatus(0);
            operationLog.setResultMessage("失败");
            String errorMsg = throwable.getMessage();
            if (errorMsg != null && errorMsg.length() > 1000) {
                errorMsg = errorMsg.substring(0, 1000);
            }
            operationLog.setErrorMessage(errorMsg);

            throw throwable;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            operationLog.setDuration(duration);
            operationLog.setCreatedAt(LocalDateTime.now().format(DATETIME_FMT));

            // 异步保存日志
            try {
                logMapper.insert(operationLog);
            } catch (Exception e) {
                log.warn("保存操作日志失败: {}", e.getMessage());
            }
        }

        return result;
    }
}