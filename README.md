# ServerAPI

Minecraft Paper 插件——通过 WebSocket 将游戏内数据实时传输至外部客户端。

## 功能

- **消息传输** — 捕获聊天消息，支持正则过滤，只推送匹配内容
- **比分板传输** — 按 objective 名称选择性推送比分板数据
- **玩家信息传输** — 推送血量、等级、位置等，按需配置字段
- **JSON 规则脚本** — 本地文件驱动，灵活定义推送规则（事件 / 定时轮询）
- **内置 Web 编辑器** — 图形化节点连线编辑器，Tailwind CSS 风格，浏览器直接访问
- **命令管理** — `/serverapi` 一键管理，仅 OP 可用

## 快速开始

### 安装

1. 下载 `ServerAPI-1.0.0-SNAPSHOT.jar`
2. 放入 Paper 1.21.x 服务器的 `plugins/` 目录
3. 启动服务器

```
plugins/
└── ServerAPI-1.0.0-SNAPSHOT.jar
```

首次启动会自动：

- 生成 `config.yml`（WS 端口 9001、HTTP 端口 9002）
- 生成随机登录密码（控制台输出）
- 创建默认空白 `rules.json`

### 连接

| 服务      | 默认端口 | 说明                                            |
| --------- | -------- | ----------------------------------------------- |
| WebSocket | `9001`   | 数据推送，客户端连接此端口接收实时数据          |
| HTTP      | `9002`   | Web 编辑器，浏览器访问 `http://<服务器IP>:9002` |

### 命令

```
/serverapi reload              — 重新加载 rules.json
/serverapi enable <rule_id>    — 启用指定规则
/serverapi disable <rule_id>   — 禁用指定规则
/serverapi enable-all          — 一键启用全部规则
/serverapi disable-all         — 一键禁用全部规则
/serverapi setport ws <port>   — 设置 WebSocket 端口（重启生效）
/serverapi setport http <port> — 设置 HTTP 端口（重启生效）
/serverapi password            — 重新生成 Web 编辑器登录密码
/serverapi status              — 查看插件运行状态
/serverapi editor              — 显示编辑器访问地址
```

## 规则配置

规则文件位于 `plugins/ServerAPI/rules.json`，可通过命令 `/serverapi reload` 热重载。

```json
{
  "version": 1,
  "global_enabled": true,
  "rules": {
    "messages": [
      {
        "id": "msg_global",
        "enabled": true,
        "pattern": "\\[Global\\].*",
        "trigger": "event"
      }
    ],
    "scoreboard": [
      {
        "id": "sb_deaths",
        "enabled": true,
        "objective": "deaths",
        "trigger": "poll",
        "interval": 5000
      }
    ],
    "player_info": [
      {
        "id": "pi_health",
        "enabled": true,
        "fields": ["health", "level", "food"],
        "trigger": "event"
      }
    ]
  }
}
```

### 字段说明

#### 消息规则

| 字段      | 类型    | 说明            |
| --------- | ------- | --------------- |
| `id`      | string  | 唯一标识        |
| `enabled` | boolean | 是否启用        |
| `pattern` | string  | Java 正则表达式 |
| `trigger` | string  | 固定 `"event"`  |

#### 比分板规则

| 字段        | 类型    | 说明                                  |
| ----------- | ------- | ------------------------------------- |
| `id`        | string  | 唯一标识                              |
| `enabled`   | boolean | 是否启用                              |
| `objective` | string  | 比分板目标名称                        |
| `trigger`   | string  | `"event"` 或 `"poll"`                 |
| `interval`  | number  | 轮询间隔（毫秒），trigger=poll 时有效 |

#### 玩家信息规则

| 字段       | 类型     | 说明                                              |
| ---------- | -------- | ------------------------------------------------- |
| `id`       | string   | 唯一标识                                          |
| `enabled`  | boolean  | 是否启用                                          |
| `fields`   | string[] | 可选: `health`, `level`, `food`, `xp`, `location` |
| `trigger`  | string   | `"event"` 或 `"poll"`                             |
| `interval` | number   | 轮询间隔（毫秒），trigger=poll 时有效             |

## WebSocket 数据格式

每条推送为单行 JSON：

**消息：**

```json
{
  "type": "message",
  "player": "Steve",
  "content": "Hello world",
  "matched_rule": "msg_global"
}
```

**比分板：**

```json
{
  "type": "scoreboard",
  "objective": "deaths",
  "scores": { "Steve": 5, "Alex": 3 },
  "matched_rule": "sb_deaths"
}
```

**玩家信息：**

```json
{
  "type": "player_info",
  "player": "Steve",
  "health": 20.0,
  "level": 30,
  "matched_rule": "pi_health"
}
```

## Web 编辑器

浏览器访问 `http://<服务器IP>:9002`，输入控制台生成的密码登录。

- 拖拽节点到画布创建规则
- 连线到输出节点激活规则
- 点击节点编辑属性
- 保存后执行 `/serverapi reload` 生效

## 权限

| 权限节点          | 说明                     | 默认 |
| ----------------- | ------------------------ | ---- |
| `serverapi.admin` | 使用 /serverapi 管理命令 | OP   |
| `serverapi.*`     | 全部权限                 | OP   |

## 构建

```bash
# 编译
mvn compile

# 测试（32 个测试用例）
mvn test

# 打包
mvn package -DskipTests
```

产物：`target/ServerAPI-1.0.0-SNAPSHOT.jar`

## 技术栈

| 组件         | 选型                         |
| ------------ | ---------------------------- |
| 平台         | Paper 1.21.x                 |
| 语言         | Java 21                      |
| 构建         | Maven                        |
| WS/HTTP 服务 | Netty 4.1                    |
| JSON         | Gson 2.11                    |
| 前端编辑器   | 原生 JS + Tailwind CSS + SVG |
| 测试         | JUnit 5                      |

## 项目文档

- [CLAUDE.md](CLAUDE.md) — 项目规范与开发指南
- [plan.md](plan.md) — 设计文档
- [logmade.md](logmade.md) — 开发日志
