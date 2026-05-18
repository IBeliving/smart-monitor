package com.smartmonitor.annotation;

import java.lang.annotation.*;

/**
 * 操作日志注解
 * 标注在 Service 方法上，自动记录操作日志
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OpLog {

    /** 日志类型: LOGIN/CAMERA/ALERT/RECORDING/USER/SYSTEM */
    String type();

    /** 操作模块 */
    String module() default "";

    /** 操作动作 */
    String action() default "";

    /** 描述 */
    String description() default "";
}