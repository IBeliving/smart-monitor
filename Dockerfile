# =============================================================================
# SmartMonitor — 生产部署 Dockerfile
# SSH 远程开发（Trae/Cursor） + Xvfb 虚拟显示 + JavaFX 桌面应用
# =============================================================================

# 1. 基础镜像 — Eclipse Temurin JDK 17（Spring Boot 3.2.5 需要 Java 17+）
FROM eclipse-temurin:17-jdk-jammy

# =============================================================================
# 2. 安装必要环境
#    - maven:         Java 构建工具
#    - openssh-server: SSH 远程登录（Trae/Cursor 远程开发）
#    - git:           Git 版本控制
#    - xvfb / x11vnc: JavaFX 虚拟显示（桌面应用必需）
#    - ffmpeg / libav: JavaCV 原生库依赖
#    - fontconfig:    JavaFX 字体渲染
#    - procps / tini: 进程管理 / init 进程
# =============================================================================
RUN apt-get update && \
    apt-get install -y \
        maven \
        openssh-server \
        git \
        xvfb \
        x11vnc \
        x11-utils \
        ffmpeg \
        libavcodec-extra \
        libavformat-dev \
        libavcodec-dev \
        libavutil-dev \
        libswscale-dev \
        fontconfig \
        fonts-dejavu-core \
        procps \
        tini && \
    apt-get clean && \
    rm -rf /var/lib/apt/lists/* && \
    fc-cache -fv

# =============================================================================
# 3. 配置 SSH（root 密码登录，用于 Trae/Cursor 远程连接）
# =============================================================================
RUN mkdir /var/run/sshd && \
    echo 'root:root' | chpasswd && \
    sed -i 's/#PermitRootLogin prohibit-password/PermitRootLogin yes/' /etc/ssh/sshd_config && \
    sed -i 's/#PasswordAuthentication yes/PasswordAuthentication yes/' /etc/ssh/sshd_config && \
    sed -i 's/#Port 22/Port 22/' /etc/ssh/sshd_config

# =============================================================================
# 4. 设置工作目录
# =============================================================================
WORKDIR /app

# =============================================================================
# 5. 拷贝完整仓库（含 .git），还原至初始现场
# =============================================================================
# 将宿主机构建上下文中的 repo/ 子目录复制到容器 /app 下
COPY ./repo/ ./

# 还原到 Agent 启动前的基准提交，确保容器内仓库状态 = 初始现场
RUN git config --global user.email "deploy@smartmonitor" && \
    git config --global user.name "Deploy" && \
    git init && \
    git checkout -f 1f512e5 && \
    git clean -fd

# =============================================================================
# 6. 使用 Maven 构建项目（跳过测试）
# =============================================================================
RUN mvn clean package -DskipTests

# =============================================================================
# 7. 创建运行时数据目录
# =============================================================================
RUN mkdir -p /app/data/recordings /app/data/snapshots /app/data/logs

# =============================================================================
# 8. 暴露端口
#    22   — SSH（Trae/Cursor 远程连接）
#    5900 — VNC（JavaFX 桌面 GUI，可选）
# =============================================================================
EXPOSE 22 5900

# =============================================================================
# 9. 创建启动脚本
# =============================================================================
RUN cat > /start.sh <<'SCRIPT'
#!/bin/bash
# =============================================================================
# SmartMonitor 容器启动脚本
# 职责：1) 启动 SSH Daemon  2) 启动 Xvfb 虚拟显示  3) 启动 Java 应用
# =============================================================================
set -e

# ---------- 启动 SSH ----------
echo "[SSH] 启动 SSH Daemon..."
/usr/sbin/sshd

# ---------- 启动虚拟显示（JavaFX 必需） -----repo-----
DISPLAY_NUM="${DISPLAY_NUM:-99}"
DISPLAY=":${DISPLAY_NUM}"
export DISPLAY
SCREEN_RESOLUTION="${SCREEN_RESOLUTION:-1440x900x24}"

rm -f /tmp/.X"${DISPLAY_NUM}"-lock /tmp/.X11-unix/X"${DISPLAY_NUM}"
Xvfb "${DISPLAY}" -screen 0 "${SCREEN_RESOLUTION}" -ac &
for i in $(seq 1 10); do
    if xdpyinfo -display "${DISPLAY}" >/dev/null 2>&1; then
        echo "[Xvfb] 虚拟显示就绪 :${DISPLAY_NUM}"
        break
    fi
    sleep 0.3
done

# ---------- 启动 Java 应用 ----------
echo "[App] 启动 SmartMonitor..."
echo "      工作目录: /app"
echo "      Git HEAD: $(git rev-parse --short HEAD 2>/dev/null || echo 'N/A')"

exec java \
    -Djava.awt.headless=false \
    -Dapp.data-dir="/app/data" \
    -Dlogging.file.name="/app/data/logs/smartmonitor.log" \
    -jar /app/target/smart-monitor-1.0.0.jar
SCRIPT
RUN chmod +x /start.sh

# =============================================================================
# 10. 默认启动命令
# =============================================================================
CMD ["/start.sh"]
