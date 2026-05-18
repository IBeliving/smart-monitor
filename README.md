# SmartMonitor 智能视频监控系统

<p align="center">
  <img src="src/main/resources/images/logo.png" alt="SmartMonitor Logo" width="128"/>
</p>

<p align="center">
  <a href="https://github.com/anthropics/claude-code">
    <img src="https://img.shields.io/badge/Author-Claude%20Code-blue" alt="Author"/>
  </a>
  <a href="https://www.java.com/">
    <img src="https://img.shields.io/badge/Java-17+-green" alt="Java"/>
  </a>
  <a href="https://spring.io/projects/spring-boot">
    <img src="https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen" alt="Spring Boot"/>
  </a>
  <a href="https://openjfx.io/">
    <img src="https://img.shields.io/badge/JavaFX-21-red" alt="JavaFX"/>
  </a>
  <a href="https://github.com/bytedeco/javacv">
    <img src="https://img.shields.io/badge/JavaCV-1.5.10-orange" alt="JavaCV"/>
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-yellow" alt="License"/>
  </a>
</p>

## 项目简介

SmartMonitor 是一款功能强大的桌面端智能视频监控系统，采用 **Spring Boot + JavaFX** 技术栈开发，集成了实时视频监控、录像管理、告警处理和人脸识别等核心功能。

### 主要特性

- **多协议支持**：支持 USB 摄像头、RTSP、HTTP、ONVIF 等多种视频源
- **实时监控**：支持多路视频流同时观看，网格布局灵活配置
- **智能录像**：支持手动录像、定时录像、告警触发录像多种模式
- **告警管理**：支持运动检测、信号丢失、AI 人脸识别等多种告警类型
- **人脸识别**：集成 YOLOv8 人脸检测与特征比对功能
- **水印功能**：视频和截图支持自定义水印（时间戳、摄像头名称等）
- **权限管理**：基于角色的细粒度权限控制（RBAC）
- **日志审计**：完整的操作日志记录与查询

---

## 技术架构

### 技术栈

| 类别 | 技术 | 版本 |
|------|------|------|
| 后端框架 | Spring Boot | 3.2.5 |
| 桌面UI | JavaFX | 21.0.2 |
| 视频处理 | JavaCV (FFmpeg) | 1.5.10 |
| 数据库 | SQLite | 3.45.3.0 |
| ORM | MyBatis-Plus | 3.5.6 |
| 认证授权 | Sa-Token | 1.38.0 |
| 工具库 | Hutool | 5.8.27 |
| Java版本 | JDK | 17+ |

### 系统架构图

```
┌─────────────────────────────────────────────────────────────┐
│                      SmartMonitor                            │
├─────────────────────────────────────────────────────────────┤
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────────────┐  │
│  │   UI 层      │  │  控制层     │  │    服务层           │  │
│  │  JavaFX     │  │ Controller  │  │  Business Service   │  │
│  └─────────────┘  └─────────────┘  └─────────────────────┘  │
├─────────────────────────────────────────────────────────────┤
│  ┌─────────────────────────────────────────────────────────┐│
│  │                    核心功能模块                          ││
│  │  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐  ││
│  │  │ 视频流   │ │ 录像管理 │ │ 告警管理 │ │ 人脸识别 │  ││
│  │  │ 服务     │ │ 服务     │ │ 服务     │ │ 服务     │  ││
│  │  └──────────┘ └──────────┘ └──────────┘ └──────────┘  ││
│  └─────────────────────────────────────────────────────────┘│
├─────────────────────────────────────────────────────────────┤
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────────────┐  │
│  │  数据访问层  │  │  工具类    │  │   AI 模型           │  │
│  │ MyBatis-Plus│  │  Hutool    │  │ YOLOv8/ArcFace      │  │
│  └─────────────┘  └─────────────┘  └─────────────────────┘  │
├─────────────────────────────────────────────────────────────┤
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────────────┐  │
│  │  SQLite    │  │ JavaCV/FFmpeg│  │   Sa-Token         │  │
│  │  数据库    │  │ 视频编解码  │  │   认证授权         │  │
│  └─────────────┘  └─────────────┘  └─────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
```

---

## 功能模块

### 1. 登录认证
- 用户名/密码登录
- BCrypt 密码加密存储
- 会话管理（Sa-Token）
- 记住密码功能

### 2. 摄像头管理
- 摄像头分组管理
- 支持多种类型：
  - **USB 摄像头**：本地 USB 设备
  - **RTSP**：实时流协议
  - **HTTP**：HTTP 视频流
  - **ONVIF**：ONVIF 协议设备
- 摄像头状态监控（在线/离线/异常）
- 摄像头信息配置（分辨率、帧率、位置等）

### 3. 实时监控
- 多路视频流同时观看
- 视频网格布局（1x1, 2x2, 3x3 等）
- 手动截图（支持水印）
- 手动录像
- 云台控制（PTZ）

### 4. 录像管理
- 三种录像模式：
  - 手动录像：用户手动启动/停止
  - 定时录像：按计划时间自动录制
  - 告警触发：检测到异常时自动录制
- 录像回放
- 录像文件管理（查询、删除）
- 自动清理（按天数）

### 5. 告警管理
- 告警类型：
  - **MOTION**：运动检测
  - **SIGNAL_LOST**：信号丢失
  - **MANUAL**：手动告警
  - **AI**：AI 智能告警
- 告警级别：信息、警告、危险、严重
- 告警处理状态：未处理、已确认、已处理、已忽略
- 告警截图/视频片段保存

### 6. 人脸识别
- YOLOv8 人脸检测
- 人脸特征提取
- 人脸比对（相似度计算）
- 告警触发

### 7. 系统设置
- 视频参数配置（分辨率、帧率）
- 录像参数配置
- 告警参数配置
- 主题切换（深色/浅色）
- 水印配置（时间戳、名称、位置）

### 8. 用户管理
- 用户 CRUD 操作
- 角色分配
- 密码重置
- 状态管理

### 9. 日志管理
- 操作日志记录
- 日志查询与筛选
- 日志清理

---

## 数据库表结构

| 表名 | 说明 |
|------|------|
| `sys_user` | 用户表 |
| `sys_role` | 角色表 |
| `sys_user_role` | 用户角色关联表 |
| `sys_permission` | 权限表 |
| `sys_role_permission` | 角色权限关联表 |
| `sys_operation_log` | 操作日志表 |
| `sys_config` | 系统配置表 |
| `mon_camera` | 摄像头表 |
| `mon_camera_group` | 摄像头分组表 |
| `mon_recording` | 录像记录表 |
| `mon_alert_record` | 告警记录表 |

### 初始角色

| 角色编码 | 角色名称 | 权限 |
|----------|----------|------|
| ADMIN | 管理员 | 拥有系统所有权限 |
| OPERATOR | 操作员 | 可操作摄像头、查看告警、管理录像 |
| VIEWER | 观察员 | 仅可查看实时监控和告警记录 |

---

## 项目目录结构

```
smart-monitor/
├── src/
│   ├── main/
│   │   ├── java/com/smartmonitor/
│   │   │   ├── SmartMonitorApplication.java    # 启动类
│   │   │   ├── JavaFXApplication.java           # JavaFX 入口
│   │   │   ├── StageInitializer.java            # 窗口初始化
│   │   │   ├── annotation/                      # 自定义注解
│   │   │   ├── aspect/                          # AOP 切面
│   │   │   ├── common/                          # 通用类
│   │   │   │   ├── enums/                       # 枚举
│   │   │   │   ├── exception/                   # 异常处理
│   │   │   │   ├── Result.java                  # 响应封装
│   │   │   │   └── Constants.java               # 常量
│   │   │   ├── component/                       # UI 组件
│   │   │   ├── config/                          # 配置类
│   │   │   ├── controller/                      # 控制器
│   │   │   ├── entity/                          # 实体类
│   │   │   ├── init/                            # 初始化
│   │   │   ├── mapper/                          # 数据访问层
│   │   │   ├── service/                         # 业务服务
│   │   │   ├── util/                            # 工具类
│   │   │   └── yolo/                            # AI 人脸识别
│   │   └── resources/
│   │       ├── application.yml                  # 配置文件
│   │       ├── logback-spring.xml               # 日志配置
│   │       ├── fxml/                            # FXML 界面文件
│   │       ├── css/                             # 样式文件
│   │       ├── sql/                             # 数据库脚本
│   │       ├── mapper/                          # MyBatis 映射
│   │       ├── images/                          # 图片资源
│   │       └── models/                          # AI 模型文件
│   └── test/
│       └── java/
├── data/                                          # 数据目录（运行时生成）
│   ├── smartmonitor.db                           # SQLite 数据库
│   ├── recordings/                               # 录像文件
│   ├── snapshots/                                # 截图文件
│   └── logs/                                     # 日志文件
├── pom.xml                                        # Maven 配置
└── README.md                                      # 项目说明
```
模型链接: https://pan.quark.cn/s/87288a4c5a4a

---

## 快速开始

### 环境要求

- **JDK**: 17 或更高版本
- **Maven**: 3.8+
- **系统**: Windows / macOS / Linux

### 编译运行

```bash
# 克隆项目
git clone <repository-url>
cd smart-monitor

# 编译项目
mvn clean package -DskipTests

# 运行项目
mvn spring-boot:run

# 或使用 JavaFX 插件运行
mvn javafx:run
```

### 打包为可执行 JAR

```bash
mvn clean package
java -jar target/smart-monitor-1.0.0.jar
```

### 首次登录

项目启动后，使用以下默认账号登录：

| 用户名 | 密码 | 角色 |
|--------|------|------|
| admin | admin123 | 管理员 |
| operator | operator123 | 操作员 |
| viewer | viewer123 | 观察员 |

> ⚠️ **安全提示**：首次登录后请及时修改默认密码！

---

## 配置说明

### 配置文件位置

配置文件位于 `src/main/resources/application.yml`

### 主要配置项

```yaml
# 应用配置
app:
  data-dir: ./data              # 数据根目录
  window:
    width: 1440                 # 窗口宽度
    height: 900                 # 窗口高度
  video:
    default-width: 1280         # 默认视频宽度
    default-height: 720         # 默认视频高度
    default-fps: 25             # 默认帧率
  recording:
    save-dir: ./data/recordings # 录像保存目录
    format: mp4                 # 录像格式
    auto-clean-days: 30         # 自动清理天数
  snapshot:
    save-dir: ./data/snapshots  # 截图保存目录
    format: jpg                 # 截图格式
  alert:
    enabled: true               # 告警启用
    sound-enabled: true         # 告警声音
    popup-enabled: true         # 告警弹窗
```

---

## 常见问题

### 1. 视频流连接失败

- 检查摄像头 IP 地址和端口是否正确
- 确认网络连通性
- 验证用户名密码是否正确
- 查看日志文件获取详细错误信息

### 2. JavaCV 加载失败

- 确保使用 `javacv-platform` 依赖（包含所有平台库）
- 如需特定平台，使用对应的平台依赖

### 3. 数据库初始化失败

- 检查 `./data` 目录是否有写入权限
- 确保 SQLite 驱动正常加载

### 4. 内存占用过高

- 适当减小视频流的分辨率和帧率
- 限制同时观看的摄像头数量
- 调整线程池配置

---

## 开发指南

### 添加新的视频源类型

1. 在 `CameraService` 中添加连接逻辑
2. 在 `VideoStreamTask` 中实现帧获取
3. 在前端添加对应的配置界面

### 添加新的告警类型

1. 在 `AlertType` 枚举中添加类型
2. 实现告警检测逻辑
3. 在告警记录表中添加对应字段

### 自定义 UI 主题

修改 `src/main/resources/css/dark-tech.css` 文件

---

## 更新日志

### v1.0.0 (2024-04)

- 初始版本发布
- 基础监控功能
- 用户权限管理
- 录像截图功能
- 水印功能
- 人脸识别功能

---

## 许可证

MIT License - 请查看 [LICENSE](LICENSE) 文件

---

## 贡献指南

欢迎提交 Issue 和 Pull Request！

---

## 联系方式

- 项目作者：i_believing@126.com
- 问题反馈：GitHub Issues
