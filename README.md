# 中小公司 HR 的 AI 简历助手

面向自己招人的中小公司。目标是把多个渠道收到的简历集中起来，由 AI 帮 HR 解析、查重、初筛和准备面试，每条结论都能点回简历原文。

系统有两条底线：

- **先授权，再检索。** 先算出当前员工能看哪些简历，再只在这个范围里搜索。没有权限的内容不会进入模型。
- **高风险动作先人工审批。** AI 只能提出「给候选人发面试邀请」这类动作，有人点了同意才会执行。

> **项目状态：开发中。** 目前能运行的是 `core-service` 的健康检查和令牌认证，其余功能见[当前进度](#当前进度)。仓库里的公司、员工和候选人数据都是编造的。

## 当前进度

| 功能 | 状态 |
| --- | --- |
| 健康检查、演示令牌认证、查询当前员工 | ✅ 已完成，8 个自动化测试 |
| 权限门卫、查看简历接口 | 🚧 进行中 |
| PostgreSQL 数据库、投递授权与撤回 | 📋 计划中 |
| 模型网关、简历解析、授权检索与引用 | 📋 计划中 |
| 企业登录、投递页、招聘邮箱、飞书通知 | 📋 计划中 |
| 招聘 Agent、飞书卡片审批 | 📋 计划中 |
| 网页前端、服务器部署 | 📋 计划中 |

## 架构

实线框是已经有代码的部分，虚线框是计划中的部分。

```mermaid
flowchart LR
    U["HR / 用人经理"] --> C
    subgraph N["内网"]
        C["core-service<br/>Java · Spring Boot<br/>认证、权限、业务、审批"]
        A["ai-service<br/>Python · FastAPI<br/>解析、检索、问答、Agent"]
        G["model-gateway<br/>Java · Spring Boot<br/>唯一持有模型 Key"]
        D[("PostgreSQL<br/>+ pgvector")]
    end
    C -->|带上授权范围| A
    A --> G
    C --> D
    A --> D
    G --> M["大模型 API"]
    C --> F["飞书 / 企业微信"]

    classDef plan stroke-dasharray: 5 5
    class A,G,D,M,F plan
```

- 外部只能访问 `core-service`，权限也只在这里判断。
- `ai-service` 收到的请求里没有授权范围，就拒绝检索。
- 所有模型调用都经过 `model-gateway`，其他服务拿不到模型 Key。

这样分工的原因和代价写在 [ADR-004 Java 与 Python 的分工](docs/adr/004-Java与Python分工.md)。

## 快速开始

需要 JDK 21 和 Maven 3.9 以上。下面的命令在 Windows PowerShell 里运行，都在仓库根目录执行。

**1. 准备演示令牌**

新建文件 `local/demo-tokens.json`（`local/` 已被 Git 忽略），内容如下。把两个 `token` 换成各不相同的随机字符串，至少 32 个字符，太短或重复时程序会拒绝启动。

```json
{
  "tokens": [
    {
      "token": "换成随机字符串1",
      "tenant_id": "tenant-1",
      "user_id": "user-a",
      "role": "RECRUITER",
      "job_ids": ["job-1"]
    },
    {
      "token": "换成随机字符串2",
      "tenant_id": "tenant-1",
      "user_id": "manager-1",
      "role": "HIRING_MANAGER",
      "job_ids": ["job-1"]
    }
  ]
}
```

这条命令每运行一次，就生成一个 64 位的随机字符串：

```powershell
[guid]::NewGuid().ToString("N") + [guid]::NewGuid().ToString("N")
```

**2. 启动**

```powershell
$env:RDA_DEMO_TOKENS_FILE = "$PWD\local\demo-tokens.json"
mvn -f core-service spring-boot:run
```

**3. 试一下**

服务启动后会占住当前终端，另开一个终端运行：

```powershell
curl.exe -i http://localhost:8081/health
curl.exe -i http://localhost:8081/api/v1/me
curl.exe -i -H "Authorization: Bearer 你的令牌" http://localhost:8081/api/v1/me
```

三条请求依次返回 200、401、200。

## 接口

| 方法 | 路径 | 需要令牌 | 说明 |
| --- | --- | --- | --- |
| GET | `/health` | 否 | 健康检查 |
| GET | `/api/v1/me` | 是 | 返回当前员工的公司、角色和负责的职位 |

带上 HR 的令牌访问 `/api/v1/me`，返回：

```json
{
  "tenant_id": "tenant-1",
  "user_id": "user-a",
  "role": "RECRUITER",
  "job_ids": ["job-1"]
}
```

身份只认令牌，在网址或请求头里自己填写 `tenant_id`、`user_id` 不起作用。没带令牌和令牌错误得到的 401 完全相同。

## 运行测试

```powershell
mvn -f core-service test
```

测试会自己生成临时令牌文件，不需要先做「快速开始」里的准备。覆盖的内容包括：缺少令牌、错误令牌、两种角色的正常访问、伪造公司和用户，以及日志里不出现令牌。

## 技术栈

| 用途 | 已使用 | 计划使用 |
| --- | --- | --- |
| 业务服务 | Java 21、Spring Boot 4.1、Spring Security | MyBatis-Plus、Flyway |
| 测试 | JUnit、AssertJ、MockMvc | Testcontainers |
| AI 服务 | — | Python、FastAPI、LangGraph |
| 数据 | — | PostgreSQL、pgvector |
| 前端 | — | React、TypeScript、Ant Design |
| 部署 | — | Docker Compose、GitHub Actions |

## 目录

```text
recruit-rag-platform/
├── core-service/      Java 业务服务，唯一对外的入口
│   └── src/main/java/com/recruitrag/core/
│       ├── access/    员工身份和角色
│       ├── auth/      令牌认证、安全配置、/api/v1/me
│       └── health/    健康检查
└── docs/              需求、设计和决策记录
    └── adr/           架构决策记录
```

## 文档

- [项目总体规划](docs/00_项目总体规划.md)
- [企业招聘领域需求](docs/08_招聘服务公司领域需求.md)
- [B0 数据表设计](docs/10_B0数据表设计.md)
- [ADR-002 权限先于检索与工具调用](docs/adr/002-权限先于检索与工具调用.md)
- [ADR-003 默认只读与审批写入](docs/adr/003-默认只读与审批写入.md)
- [ADR-004 Java 与 Python 的分工](docs/adr/004-Java与Python分工.md)