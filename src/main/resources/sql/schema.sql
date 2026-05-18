-- ===================================================================
-- SmartMonitor 数据库建表脚本 (SQLite)
-- ===================================================================

-- -------------------------------------------------------------------
-- 1. 角色表
-- -------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_role
(
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    role_code   TEXT    NOT NULL UNIQUE,                  -- 角色编码: ADMIN/OPERATOR/VIEWER
    role_name   TEXT    NOT NULL,                         -- 角色名称
    description TEXT    DEFAULT '',                       -- 描述
    sort_order  INTEGER DEFAULT 0,                        -- 排序
    status      INTEGER DEFAULT 1,                        -- 状态: 0禁用 1启用
    created_at  TEXT    DEFAULT (datetime('now','localtime')),
    updated_at  TEXT    DEFAULT (datetime('now','localtime'))
);

-- -------------------------------------------------------------------
-- 2. 用户表
-- -------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_user
(
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    username      TEXT    NOT NULL UNIQUE,                -- 用户名
    password      TEXT    NOT NULL,                       -- 密码(BCrypt加密)
    nickname      TEXT    DEFAULT '',                     -- 昵称
    avatar        TEXT    DEFAULT '',                     -- 头像路径
    email         TEXT    DEFAULT '',                     -- 邮箱
    phone         TEXT    DEFAULT '',                     -- 手机号
    status        INTEGER DEFAULT 1,                      -- 状态: 0禁用 1启用
    last_login_at TEXT    DEFAULT NULL,                   -- 最后登录时间
    last_login_ip TEXT    DEFAULT '',                     -- 最后登录IP
    login_count   INTEGER DEFAULT 0,                      -- 登录次数
    remark        TEXT    DEFAULT '',                     -- 备注
    deleted       INTEGER DEFAULT 0,                      -- 逻辑删除: 0未删除 1已删除
    created_at    TEXT    DEFAULT (datetime('now','localtime')),
    updated_at    TEXT    DEFAULT (datetime('now','localtime'))
);

-- -------------------------------------------------------------------
-- 3. 用户角色关联表
-- -------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_user_role
(
    id      INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,                            -- 用户ID
    role_id INTEGER NOT NULL,                            -- 角色ID
    UNIQUE (user_id, role_id)
);

-- -------------------------------------------------------------------
-- 4. 操作日志表
-- -------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_operation_log
(
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id        INTEGER DEFAULT NULL,                  -- 操作人ID
    username       TEXT    DEFAULT '',                    -- 操作人用户名
    log_type       TEXT    NOT NULL,                      -- 日志类型: LOGIN/CAMERA/ALERT/RECORDING/USER/SYSTEM
    module         TEXT    DEFAULT '',                    -- 操作模块
    action         TEXT    DEFAULT '',                    -- 操作动作
    description    TEXT    DEFAULT '',                    -- 操作描述
    request_params TEXT    DEFAULT '',                    -- 请求参数(JSON)
    result_status  INTEGER DEFAULT 1,                     -- 执行结果: 0失败 1成功
    result_message TEXT    DEFAULT '',                    -- 结果消息
    error_message  TEXT    DEFAULT '',                    -- 错误信息
    ip_address     TEXT    DEFAULT '',                    -- 操作IP
    duration       INTEGER DEFAULT 0,                     -- 执行耗时(毫秒)
    created_at     TEXT    DEFAULT (datetime('now','localtime'))
);

-- -------------------------------------------------------------------
-- 5. 系统配置表
-- -------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_config
(
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    config_key   TEXT NOT NULL UNIQUE,                    -- 配置键
    config_value TEXT DEFAULT '',                         -- 配置值
    config_type  TEXT DEFAULT 'STRING',                   -- 值类型: STRING/INTEGER/BOOLEAN/JSON
    description  TEXT DEFAULT '',                         -- 描述
    sort_order   INTEGER DEFAULT 0,                       -- 排序
    created_at   TEXT DEFAULT (datetime('now','localtime')),
    updated_at   TEXT DEFAULT (datetime('now','localtime'))
);

-- -------------------------------------------------------------------
-- 6. 摄像头分组表
-- -------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS mon_camera_group
(
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    group_name  TEXT    NOT NULL,                         -- 分组名称
    parent_id   INTEGER DEFAULT 0,                        -- 父分组ID, 0为顶级
    sort_order  INTEGER DEFAULT 0,                        -- 排序
    description TEXT    DEFAULT '',                       -- 描述
    deleted     INTEGER DEFAULT 0,
    created_at  TEXT    DEFAULT (datetime('now','localtime')),
    updated_at  TEXT    DEFAULT (datetime('now','localtime'))
);

-- -------------------------------------------------------------------
-- 7. 摄像头表
-- -------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS mon_camera
(
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    camera_name     TEXT    NOT NULL,                     -- 摄像头名称
    camera_code     TEXT    NOT NULL UNIQUE,              -- 摄像头编码(唯一标识)
    group_id        INTEGER DEFAULT 0,                    -- 所属分组ID
    camera_type     INTEGER DEFAULT 0,                    -- 类型: 0=USB, 1=RTSP, 2=HTTP, 3=ONVIF
    url             TEXT    NOT NULL,                     -- 连接地址/设备索引
    username        TEXT    DEFAULT '',                   -- 认证用户名
    password        TEXT    DEFAULT '',                   -- 认证密码
    brand           TEXT    DEFAULT '',                   -- 品牌(海康/大华/宇视等)
    model           TEXT    DEFAULT '',                   -- 型号
    resolution      TEXT    DEFAULT '1280x720',           -- 分辨率
    fps             INTEGER DEFAULT 25,                   -- 帧率
    location        TEXT    DEFAULT '',                   -- 安装位置
    longitude       REAL    DEFAULT 0,                    -- 经度
    latitude        REAL    DEFAULT 0,                    -- 纬度
    status          INTEGER DEFAULT 0,                    -- 在线状态: 0离线 1在线 2异常
    recording       INTEGER DEFAULT 0,                    -- 是否正在录像: 0否 1是
    enabled         INTEGER DEFAULT 1,                    -- 是否启用: 0禁用 1启用
    snapshot_url    TEXT    DEFAULT '',                   -- 最新截图路径
    last_online_at  TEXT    DEFAULT NULL,                 -- 最后在线时间
    sort_order      INTEGER DEFAULT 0,                    -- 排序
    extra_config    TEXT    DEFAULT '{}',                 -- 扩展配置(JSON)
    remark          TEXT    DEFAULT '',                   -- 备注
    deleted         INTEGER DEFAULT 0,
    created_at      TEXT    DEFAULT (datetime('now','localtime')),
    updated_at      TEXT    DEFAULT (datetime('now','localtime'))
);

-- -------------------------------------------------------------------
-- 8. 告警记录表
-- -------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS mon_alert_record
(
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    camera_id      INTEGER NOT NULL,                      -- 摄像头ID
    camera_name    TEXT    DEFAULT '',                    -- 摄像头名称(冗余)
    alert_type     TEXT    NOT NULL,                      -- 告警类型: MOTION/SIGNAL_LOST/MANUAL/AI
    alert_level    INTEGER DEFAULT 1,                     -- 告警级别: 1=信息 2=警告 3=危险 4=严重
    alert_score    INTEGER DEFAULT 0,                     -- 告警评分(0-100)
    title          TEXT    DEFAULT '',                    -- 告警标题
    description    TEXT    DEFAULT '',                    -- 告警描述
    snapshot_path  TEXT    DEFAULT '',                    -- 告警截图路径
    video_path     TEXT    DEFAULT '',                    -- 告警视频片段路径
    handle_status  INTEGER DEFAULT 0,                     -- 处理状态: 0未处理 1已确认 2已处理 3已忽略
    handle_user    TEXT    DEFAULT '',                    -- 处理人
    handle_time    TEXT    DEFAULT NULL,                  -- 处理时间
    handle_remark  TEXT    DEFAULT '',                    -- 处理备注
    extra_data     TEXT    DEFAULT '{}',                  -- 扩展数据(JSON, 如AI检测结果)
    created_at     TEXT    DEFAULT (datetime('now','localtime'))
);

-- -------------------------------------------------------------------
-- 9. 录像记录表
-- -------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS mon_recording
(
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    camera_id     INTEGER NOT NULL,                       -- 摄像头ID
    camera_name   TEXT    DEFAULT '',                     -- 摄像头名称(冗余)
    file_name     TEXT    NOT NULL,                       -- 文件名
    file_path     TEXT    NOT NULL,                       -- 文件路径
    file_size     INTEGER DEFAULT 0,                      -- 文件大小(字节)
    format        TEXT    DEFAULT 'mp4',                  -- 文件格式
    duration      INTEGER DEFAULT 0,                      -- 时长(秒)
    width         INTEGER DEFAULT 0,                      -- 分辨率宽
    height        INTEGER DEFAULT 0,                      -- 分辨率高
    record_type   INTEGER DEFAULT 0,                      -- 录制类型: 0=手动 1=定时 2=告警触发
    start_time    TEXT    NOT NULL,                       -- 开始时间
    end_time      TEXT    DEFAULT NULL,                   -- 结束时间
    status        INTEGER DEFAULT 0,                      -- 状态: 0录制中 1已完成 2异常
    deleted       INTEGER DEFAULT 0,
    created_at    TEXT    DEFAULT (datetime('now','localtime'))
);

-- ===================================================================
-- 索引
-- ===================================================================

-- 用户表索引
CREATE INDEX IF NOT EXISTS idx_sys_user_username ON sys_user (username);
CREATE INDEX IF NOT EXISTS idx_sys_user_status ON sys_user (status, deleted);

-- 操作日志索引
CREATE INDEX IF NOT EXISTS idx_sys_log_user ON sys_operation_log (user_id);
CREATE INDEX IF NOT EXISTS idx_sys_log_type ON sys_operation_log (log_type);
CREATE INDEX IF NOT EXISTS idx_sys_log_created ON sys_operation_log (created_at);

-- 摄像头索引
CREATE INDEX IF NOT EXISTS idx_mon_camera_code ON mon_camera (camera_code);
CREATE INDEX IF NOT EXISTS idx_mon_camera_group ON mon_camera (group_id);
CREATE INDEX IF NOT EXISTS idx_mon_camera_status ON mon_camera (status, enabled, deleted);

-- 告警记录索引
CREATE INDEX IF NOT EXISTS idx_mon_alert_camera ON mon_alert_record (camera_id);
CREATE INDEX IF NOT EXISTS idx_mon_alert_type ON mon_alert_record (alert_type);
CREATE INDEX IF NOT EXISTS idx_mon_alert_level ON mon_alert_record (alert_level);
CREATE INDEX IF NOT EXISTS idx_mon_alert_status ON mon_alert_record (handle_status);
CREATE INDEX IF NOT EXISTS idx_mon_alert_created ON mon_alert_record (created_at);

-- 录像记录索引
CREATE INDEX IF NOT EXISTS idx_mon_recording_camera ON mon_recording (camera_id);
CREATE INDEX IF NOT EXISTS idx_mon_recording_time ON mon_recording (start_time, end_time);
CREATE INDEX IF NOT EXISTS idx_mon_recording_status ON mon_recording (status, deleted);

-- ===================================================================
-- 初始数据
-- ===================================================================

-- 初始化角色
INSERT OR IGNORE INTO sys_role (role_code, role_name, description, sort_order)
VALUES ('ADMIN', '管理员', '拥有系统所有权限', 1);
INSERT OR IGNORE INTO sys_role (role_code, role_name, description, sort_order)
VALUES ('OPERATOR', '操作员', '可操作摄像头、查看告警、管理录像', 2);
INSERT OR IGNORE INTO sys_role (role_code, role_name, description, sort_order)
VALUES ('VIEWER', '观察员', '仅可查看实时监控和告警记录', 3);

-- 初始化默认分组
INSERT OR IGNORE INTO mon_camera_group (id, group_name, parent_id, sort_order, description)
VALUES (1, '默认分组', 0, 1, '默认摄像头分组');

-- 初始化系统配置
INSERT OR IGNORE INTO sys_config (config_key, config_value, config_type, description)
VALUES ('video.default.resolution', '1280x720', 'STRING', '默认视频分辨率');
INSERT OR IGNORE INTO sys_config (config_key, config_value, config_type, description)
VALUES ('video.default.fps', '25', 'INTEGER', '默认帧率');
INSERT OR IGNORE INTO sys_config (config_key, config_value, config_type, description)
VALUES ('recording.auto_clean_days', '30', 'INTEGER', '录像自动清理天数');
INSERT OR IGNORE INTO sys_config (config_key, config_value, config_type, description)
VALUES ('alert.default_threshold', '60', 'INTEGER', '默认告警阈值');
INSERT OR IGNORE INTO sys_config (config_key, config_value, config_type, description)
VALUES ('alert.sound_enabled', 'true', 'BOOLEAN', '告警声音是否启用');
INSERT OR IGNORE INTO sys_config (config_key, config_value, config_type, description)
VALUES ('alert.popup_enabled', 'true', 'BOOLEAN', '告警弹窗是否启用');
INSERT OR IGNORE INTO sys_config (config_key, config_value, config_type, description)
VALUES ('system.theme', 'dark', 'STRING', '系统主题');
INSERT OR IGNORE INTO sys_config (config_key, config_value, config_type, description)
VALUES ('system.language', 'zh_CN', 'STRING', '系统语言');

-- -------------------------------------------------------------------
-- 权限表
-- -------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_permission
(
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    perm_code       TEXT    NOT NULL UNIQUE,              -- 权限编码: camera:add
    perm_name       TEXT    NOT NULL,                     -- 权限名称
    module          TEXT    DEFAULT '',                   -- 所属模块
    description     TEXT    DEFAULT '',                   -- 描述
    sort_order      INTEGER DEFAULT 0,
    created_at      TEXT    DEFAULT (datetime('now','localtime'))
);

-- -------------------------------------------------------------------
-- 角色权限关联表
-- -------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_role_permission
(
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    role_id     INTEGER NOT NULL,
    perm_code   TEXT    NOT NULL,
    UNIQUE (role_id, perm_code)
);

-- -------------------------------------------------------------------
-- 初始化权限数据
-- -------------------------------------------------------------------

-- 系统权限
INSERT OR IGNORE INTO sys_permission (perm_code, perm_name, module, sort_order) VALUES
-- 摄像头管理
('camera:view',    '查看摄像头',   '摄像头管理', 101),
('camera:add',     '添加摄像头',   '摄像头管理', 102),
('camera:edit',    '编辑摄像头',   '摄像头管理', 103),
('camera:delete',  '删除摄像头',   '摄像头管理', 104),
('camera:connect', '连接摄像头',   '摄像头管理', 105),
-- 实时监控
('monitor:view',   '查看实时监控', '实时监控',   201),
('monitor:snapshot','手动截图',    '实时监控',   202),
('monitor:record', '手动录像',     '实时监控',   203),
-- 录像管理
('recording:view', '查看录像',     '录像管理',   301),
('recording:delete','删除录像',    '录像管理',   302),
-- 告警管理
('alert:view',     '查看告警',     '告警管理',   401),
('alert:handle',   '处理告警',     '告警管理',   402),
('alert:delete',   '删除告警',     '告警管理',   403),
-- 日志管理
('log:view',       '查看日志',     '日志管理',   501),
('log:clean',      '清理日志',     '日志管理',   502),
-- 用户管理
('user:view',      '查看用户',     '用户管理',   601),
('user:add',       '添加用户',     '用户管理',   602),
('user:edit',      '编辑用户',     '用户管理',   603),
('user:delete',    '删除用户',     '用户管理',   604),
('user:reset_pwd', '重置密码',     '用户管理',   605),
-- 系统设置
('settings:view',  '查看设置',     '系统设置',   701),
('settings:edit',  '修改设置',     '系统设置',   702),
-- 权限管理
('perm:view',      '查看权限',     '权限管理',   801),
('perm:assign',    '分配权限',     '权限管理',   802);

-- -------------------------------------------------------------------
-- 初始化角色权限
-- -------------------------------------------------------------------

-- ADMIN 角色拥有所有权限
INSERT OR IGNORE INTO sys_role_permission (role_id, perm_code)
SELECT r.id, p.perm_code
FROM sys_role r, sys_permission p
WHERE r.role_code = 'ADMIN';

-- OPERATOR 拥有操作权限（不含用户管理和权限管理）
INSERT OR IGNORE INTO sys_role_permission (role_id, perm_code)
SELECT r.id, p.perm_code
FROM sys_role r, sys_permission p
WHERE r.role_code = 'OPERATOR'
  AND p.perm_code NOT IN (
    'user:add','user:edit','user:delete','user:reset_pwd',
    'perm:view','perm:assign',
    'log:clean',
    'recording:delete','alert:delete'
  );

-- VIEWER 只有查看权限
INSERT OR IGNORE INTO sys_role_permission (role_id, perm_code)
SELECT r.id, p.perm_code
FROM sys_role r, sys_permission p
WHERE r.role_code = 'VIEWER'
  AND p.perm_code IN (
    'camera:view','monitor:view',
    'recording:view','alert:view','log:view','settings:view'
  );
