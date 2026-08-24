# hmdp 单体→微服务迁移设计

> **目标：** 将 hmdp（同城优选）单体 Spring Boot 应用拆分为以业务域为边界的微服务架构，部署于 Kubernetes。

## 架构总览

```
┌─────────────────────────────────────────────────────┐
│                    K8s Ingress                       │
└──────────┬──────────────────────────────────────────┘
           │
    ┌──────▼──────┐
    │   Gateway   │  Spring Cloud Gateway + JWT 校验
    │  (hmdp-gw)  │
    └──┬──┬──┬──┬─┘
       │  │  │  │
  ┌────▼┐ │  │  └──────────────────┐
  │user │ │  │                     │
  │ svc │ │  │  ┌──────────────────▼──┐
  └──┬──┘ │  │  │     ai-chat svc     │
     │    │  │  │ (LangChain4j+Qwen)  │
  ┌──▼────▼┐ │  └──────────┬──────────┘
  │feedback│ │             │
  │ svc    │ │  ┌──────────▼──────────┐
  └────────┘ │  │  shop/voucher/blog  │
             │  │   (第二批迁移)       │
             │  └─────────────────────┘
  ┌──────────▼───────────┐
  │     Nacos Server      │ 服务发现 + 配置中心
  └──────────────────────┘
```

## 服务划分

### 第一批迁移（本次执行）

| 服务 | 模块名 | 数据库 | 说明 |
|------|--------|--------|------|
| **user-service** | `hmdp-user-service` | `hmdp_user` | 登录/注册、JWT 签发、用户信息 |
| **feedback-service** | `hmdp-feedback-service` | `hmdp_feedback` | 反馈管理 |
| **ai-chat-service** | `hmdp-ai-chat-service` | 无（仅 Redis） | AI 对话 + MCP 工具 |
| **gateway** | `hmdp-gateway` | 无 | 路由 + JWT 全局校验 |
| **common** | 各服务自维护 | — | 各服务独立维护自己的工具类 |

### 后续迁移

| 服务 | 数据库 | 说明 |
|------|--------|------|
| shop-service | `hmdp_shop` | 商户 + 商户类型 + GEO |
| voucher-service | `hmdp_voucher` | 优惠券 + 秒杀 |
| order-service | `hmdp_order` | 订单（从 voucher 拆出） |
| blog-service | `hmdp_blog` | 笔记 + 评论 + 点赞 + 关注 |

## 通信方式

- **同步 REST：** OpenFeign（服务间调用）
- **异步消息：** Kafka（秒杀下单、事件驱动）
- **API 入口：** Spring Cloud Gateway（路由 + JWT 校验）

## 认证方案

user-service 提供自实现的 OAuth2 风格 JWT 端点：

- `POST /oauth2/token` — 登录获取 JWT
- `POST /oauth2/check_token` — 校验 Token 返回用户信息
- Gateway 的 GlobalFilter 校验 JWT 并将用户信息通过 Header 透传

## 分布式事务

- 第一批服务无需 Seata
- 后续毫秒场景引入 Seata TCC 模式

## 数据库拆分

每个服务独立数据库，第一批创建：
- `hmdp_user`：tb_user, tb_user_info
- `hmdp_feedback`：tb_feedback
- 数据从原 hmdp 库按域导出导入

## 部署

- **Kubernetes** 集群部署
- 每个服务独立 Deployment + Service
- Nacos 作为注册中心和配置中心
- 原单体项目保留不动，新微服务项目在 `hmdp-micro/` 目录下

## 仓库结构

```
hmdp/                          # 原单体项目，不动
└── ...

hmdp-micro/                    # 新微服务项目
├── pom.xml                    # 父 POM，Spring Boot + Spring Cloud BOM
├── hmdp-gateway/              # Spring Cloud Gateway
├── hmdp-user-service/         # 用户服务
├── hmdp-feedback-service/     # 反馈服务
├── hmdp-ai-chat-service/      # AI 对话服务
├── hmdp-shop-service/         # 第二批
├── hmdp-voucher-service/      # 第二批
├── hmdp-order-service/        # 第二批
├── hmdp-blog-service/         # 第二批
└── k8s/                       # K8s 部署文件
    ├── nacos/
    ├── gateway/
    ├── user-service/
    ├── feedback-service/
    └── ai-chat-service/
```
