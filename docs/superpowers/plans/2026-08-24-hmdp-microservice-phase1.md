# hmdp 单体→微服务迁移 Phase 1 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将 hmdp 单体应用拆分为微服务架构，完成 Phase 1 三个服务（user-service、feedback-service、ai-chat-service）+ Gateway + Nacos 的创建与部署。

**Architecture:** 新建 `hmdp-micro/` 项目，使用 Spring Cloud Alibaba + Nacos + Spring Cloud Gateway + OpenFeign。原单体项目保留不动。

**Tech Stack:** Spring Boot 2.7.4, Spring Cloud Alibaba 2021.0.5.0, Nacos, Spring Cloud Gateway, OpenFeign, MyBatis-Plus, JWT, LangChain4j, K8s

---

### 文件结构总览

```
hmdp-micro/
├── pom.xml                           # 父 POM
├── hmdp-common/                      # （可选，但暂不抽取，各服务自维护）
├── hmdp-gateway/
│   ├── pom.xml
│   └── src/main/java/com/hmdp/gateway/
│       ├── HmdpGatewayApplication.java
│       ├── config/JwtAuthGlobalFilter.java
│       └── resources/application.yaml
├── hmdp-user-service/
│   ├── pom.xml
│   └── src/main/java/com/hmdp/user/
│       ├── HmdpUserApplication.java
│       ├── controller/
│       │   ├── OAuth2Controller.java        # /oauth2/token, /oauth2/check_token
│       │   └── UserController.java
│       ├── service/
│       │   ├── IUserService.java
│       │   ├── UserServiceImpl.java
│       │   ├── JwtTokenService.java
│       │   └── ...
│       ├── mapper/
│       ├── entity/
│       ├── dto/ (Result, UserDTO, LoginFormDTO)
│       ├── utils/ (PasswordEncoder, RegexUtils, UserHolder)
│       └── resources/application.yaml
├── hmdp-feedback-service/
│   ├── pom.xml
│   └── src/main/java/com/hmdp/feedback/
│       ├── HmdpFeedbackApplication.java
│       ├── controller/FeedbackController.java
│       ├── service/FeedbackServiceImpl.java
│       ├── mapper/FeedbackMapper.java
│       ├── entity/Feedback.java
│       ├── dto/Result.java
│       └── resources/application.yaml
├── hmdp-ai-chat-service/
│   ├── pom.xml
│   └── src/main/java/com/hmdp/aichat/
│       ├── HmdpAiChatApplication.java
│       ├── controller/AiChatController.java
│       ├── service/AIChatService.java
│       ├── config/LangChain4jConfig.java
│       ├── config/MCPConfig.java
│       ├── store/RedisChatMemoryStore.java
│       ├── tools/ShopTools.java
│       ├── tools/FeedbackTools.java
│       ├── tools/VoucherTools.java
│       ├── dto/Result.java
│       └── resources/application.yaml
└── k8s/
    ├── nacos-deployment.yaml
    ├── gateway-deployment.yaml
    ├── user-service-deployment.yaml
    ├── feedback-service-deployment.yaml
    └── ai-chat-service-deployment.yaml
```

---

### Task 1: 创建父 POM 和项目目录结构

**Files:**
- Create: `hmdp-micro/pom.xml`
- Create: `hmdp-micro/hmdp-gateway/pom.xml`
- Create: `hmdp-micro/hmdp-user-service/pom.xml`
- Create: `hmdp-micro/hmdp-feedback-service/pom.xml`
- Create: `hmdp-micro/hmdp-ai-chat-service/pom.xml`

**Details:**

父 POM 管理所有子模块的依赖版本。使用 Spring Boot 2.7.4 + Spring Cloud Alibaba 2021.0.5.0（适配 Spring Boot 2.7.x）。

关键依赖版本：
- Spring Boot: 2.7.4
- Spring Cloud Alibaba: 2021.0.5.0
- Spring Cloud: 2021.0.5
- MyBatis-Plus: 3.5.2
- JJWT: 0.11.5
- LangChain4j: 1.10.0-beta18
- Redisson: 3.17.7

- [ ] **Step 1: 创建目录结构**

```bash
cd /Users/bytedance/go/hmdp/hmdp
mkdir -p hmdp-micro/hmdp-gateway/src/main/java/com/hmdp/gateway/config
mkdir -p hmdp-micro/hmdp-gateway/src/main/resources
mkdir -p hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/{controller,service,service/impl,mapper,entity,dto,utils}
mkdir -p hmdp-micro/hmdp-user-service/src/main/resources
mkdir -p hmdp-micro/hmdp-user-service/src/test/java/com/hmdp/user
mkdir -p hmdp-micro/hmdp-feedback-service/src/main/java/com/hmdp/feedback/{controller,service,service/impl,mapper,entity,dto}
mkdir -p hmdp-micro/hmdp-feedback-service/src/main/resources
mkdir -p hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/{controller,service,config,store,tools,dto}
mkdir -p hmdp-micro/hmdp-ai-chat-service/src/main/resources
mkdir -p hmdp-micro/k8s
```

- [ ] **Step 2: 创建父 POM `hmdp-micro/pom.xml`**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <groupId>com.hmdp</groupId>
    <artifactId>hmdp-micro</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <packaging>pom</packaging>

    <modules>
        <module>hmdp-gateway</module>
        <module>hmdp-user-service</module>
        <module>hmdp-feedback-service</module>
        <module>hmdp-ai-chat-service</module>
    </modules>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>2.7.4</version>
        <relativePath/>
    </parent>

    <properties>
        <maven.compiler.source>17</maven.compiler.source>
        <maven.compiler.target>17</maven.compiler.target>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
        <spring-cloud.version>2021.0.5</spring-cloud.version>
        <spring-cloud-alibaba.version>2021.0.5.0</spring-cloud-alibaba.version>
        <mybatis-plus.version>3.5.2</mybatis-plus.version>
        <jjwt.version>0.11.5</jjwt.version>
        <hutool.version>5.8.8</hutool.version>
        <langchain4j.version>1.10.0-beta18</langchain4j.version>
        <redisson.version>3.17.7</redisson.version>
    </properties>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>org.springframework.cloud</groupId>
                <artifactId>spring-cloud-dependencies</artifactId>
                <version>${spring-cloud.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
            <dependency>
                <groupId>com.alibaba.cloud</groupId>
                <artifactId>spring-cloud-alibaba-dependencies</artifactId>
                <version>${spring-cloud-alibaba.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
            <dependency>
                <groupId>com.baomidou</groupId>
                <artifactId>mybatis-plus-boot-starter</artifactId>
                <version>${mybatis-plus.version}</version>
            </dependency>
            <dependency>
                <groupId>cn.hutool</groupId>
                <artifactId>hutool-all</artifactId>
                <version>${hutool.version}</version>
            </dependency>
            <dependency>
                <groupId>io.jsonwebtoken</groupId>
                <artifactId>jjwt-api</artifactId>
                <version>${jjwt.version}</version>
            </dependency>
            <dependency>
                <groupId>io.jsonwebtoken</groupId>
                <artifactId>jjwt-impl</artifactId>
                <version>${jjwt.version}</version>
                <scope>runtime</scope>
            </dependency>
            <dependency>
                <groupId>io.jsonwebtoken</groupId>
                <artifactId>jjwt-jackson</artifactId>
                <version>${jjwt.version}</version>
                <scope>runtime</scope>
            </dependency>
            <dependency>
                <groupId>org.redisson</groupId>
                <artifactId>redisson</artifactId>
                <version>${redisson.version}</version>
            </dependency>
            <dependency>
                <groupId>dev.langchain4j</groupId>
                <artifactId>langchain4j-community-dashscope</artifactId>
                <version>${langchain4j.version}</version>
            </dependency>
            <dependency>
                <groupId>dev.langchain4j</groupId>
                <artifactId>langchain4j-mcp</artifactId>
                <version>${langchain4j.version}</version>
            </dependency>
            <dependency>
                <groupId>dev.langchain4j</groupId>
                <artifactId>langchain4j</artifactId>
                <version>1.10.0</version>
            </dependency>
        </dependencies>
    </dependencyManagement>

    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
                <configuration>
                    <excludes>
                        <exclude>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok</artifactId>
                        </exclude>
                    </excludes>
                </configuration>
            </plugin>
        </plugins>
    </build>
</project>
```

- [ ] **Step 3: 创建 gateway 子模块 POM `hmdp-micro/hmdp-gateway/pom.xml`**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <parent>
        <artifactId>hmdp-micro</artifactId>
        <groupId>com.hmdp</groupId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>
    <modelVersion>4.0.0</modelVersion>
    <artifactId>hmdp-gateway</artifactId>

    <dependencies>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-gateway</artifactId>
        </dependency>
        <dependency>
            <groupId>com.alibaba.cloud</groupId>
            <artifactId>spring-cloud-starter-alibaba-nacos-discovery</artifactId>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-api</artifactId>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-impl</artifactId>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-jackson</artifactId>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
    </dependencies>
</project>
```

- [ ] **Step 4: 创建 user-service 子模块 POM `hmdp-micro/hmdp-user-service/pom.xml`**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <parent>
        <artifactId>hmdp-micro</artifactId>
        <groupId>com.hmdp</groupId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>
    <modelVersion>4.0.0</modelVersion>
    <artifactId>hmdp-user-service</artifactId>

    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-redis</artifactId>
        </dependency>
        <dependency>
            <groupId>org.apache.commons</groupId>
            <artifactId>commons-pool2</artifactId>
        </dependency>
        <dependency>
            <groupId>com.alibaba.cloud</groupId>
            <artifactId>spring-cloud-starter-alibaba-nacos-discovery</artifactId>
        </dependency>
        <dependency>
            <groupId>com.baomidou</groupId>
            <artifactId>mybatis-plus-boot-starter</artifactId>
        </dependency>
        <dependency>
            <groupId>mysql</groupId>
            <artifactId>mysql-connector-java</artifactId>
        </dependency>
        <dependency>
            <groupId>cn.hutool</groupId>
            <artifactId>hutool-all</artifactId>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-api</artifactId>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-impl</artifactId>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>io.jsonwebtoken</groupId>
            <artifactId>jjwt-jackson</artifactId>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>
</project>
```

- [ ] **Step 5: 创建 feedback-service 子模块 POM `hmdp-micro/hmdp-feedback-service/pom.xml`**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <parent>
        <artifactId>hmdp-micro</artifactId>
        <groupId>com.hmdp</groupId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>
    <modelVersion>4.0.0</modelVersion>
    <artifactId>hmdp-feedback-service</artifactId>

    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>com.alibaba.cloud</groupId>
            <artifactId>spring-cloud-starter-alibaba-nacos-discovery</artifactId>
        </dependency>
        <dependency>
            <groupId>com.baomidou</groupId>
            <artifactId>mybatis-plus-boot-starter</artifactId>
        </dependency>
        <dependency>
            <groupId>mysql</groupId>
            <artifactId>mysql-connector-java</artifactId>
        </dependency>
        <dependency>
            <groupId>cn.hutool</groupId>
            <artifactId>hutool-all</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>
</project>
```

- [ ] **Step 6: 创建 ai-chat-service 子模块 POM `hmdp-micro/hmdp-ai-chat-service/pom.xml`**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <parent>
        <artifactId>hmdp-micro</artifactId>
        <groupId>com.hmdp</groupId>
        <version>1.0.0-SNAPSHOT</version>
    </parent>
    <modelVersion>4.0.0</modelVersion>
    <artifactId>hmdp-ai-chat-service</artifactId>

    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-redis</artifactId>
        </dependency>
        <dependency>
            <groupId>com.alibaba.cloud</groupId>
            <artifactId>spring-cloud-starter-alibaba-nacos-discovery</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.cloud</groupId>
            <artifactId>spring-cloud-starter-openfeign</artifactId>
        </dependency>
        <dependency>
            <groupId>dev.langchain4j</groupId>
            <artifactId>langchain4j-community-dashscope</artifactId>
        </dependency>
        <dependency>
            <groupId>dev.langchain4j</groupId>
            <artifactId>langchain4j-mcp</artifactId>
        </dependency>
        <dependency>
            <groupId>dev.langchain4j</groupId>
            <artifactId>langchain4j</artifactId>
        </dependency>
        <dependency>
            <groupId>cn.hutool</groupId>
            <artifactId>hutool-all</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
            <optional>true</optional>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>
</project>
```

---

### Task 2: 创建 Gateway 模块

**Files:**
- Create: `hmdp-micro/hmdp-gateway/src/main/java/com/hmdp/gateway/HmdpGatewayApplication.java`
- Create: `hmdp-micro/hmdp-gateway/src/main/java/com/hmdp/gateway/config/JwtAuthGlobalFilter.java`
- Create: `hmdp-micro/hmdp-gateway/src/main/resources/application.yaml`

- [ ] **Step 1: 创建 Gateway 启动类 `HmdpGatewayApplication.java`**

```java
package com.hmdp.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class HmdpGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(HmdpGatewayApplication.class, args);
    }
}
```

- [ ] **Step 2: 创建 JWT 校验全局过滤器 `JwtAuthGlobalFilter.java`**

```java
package com.hmdp.gateway.config;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Slf4j
@Component
public class JwtAuthGlobalFilter implements GlobalFilter, Ordered {

    @Value("${hmdp.jwt.secret}")
    private String secret;

    private SecretKey signKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT secret 长度至少 32 字节");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    private static final List<String> WHITE_LIST = List.of(
            "/oauth2/token",
            "/oauth2/check_token"
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // 白名单放行
        for (String white : WHITE_LIST) {
            if (path.startsWith(white)) {
                return chain.filter(exchange);
            }
        }

        // 获取 Authorization header
        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.warn("Missing or invalid Authorization header on path: {}", path);
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String token = authHeader.substring(7);

        try {
            JwtParser parser = Jwts.parserBuilder()
                    .setSigningKey(signKey())
                    .build();
            Claims claims = parser.parseClaimsJws(token).getBody();

            // 将用户信息通过 Header 转发给下游服务
            ServerWebExchange mutatedExchange = exchange.mutate()
                    .request(r -> r.header("X-User-Id", claims.getSubject())
                            .header("X-User-NickName", claims.get("nickName", String.class))
                            .header("X-User-Icon", claims.get("icon", String.class)))
                    .build();
            return chain.filter(mutatedExchange);

        } catch (JwtException e) {
            log.warn("JWT validation failed: {}", e.getMessage());
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
```

- [ ] **Step 3: 创建 Gateway 配置 `hmdp-micro/hmdp-gateway/src/main/resources/application.yaml`**

```yaml
server:
  port: 8080

spring:
  application:
    name: hmdp-gateway
  cloud:
    nacos:
      discovery:
        server-addr: ${NACOS_SERVER_ADDR:127.0.0.1:8848}
    gateway:
      routes:
        - id: user-service
          uri: lb://hmdp-user-service
          predicates:
            - Path=/api/user/**, /oauth2/**
        - id: feedback-service
          uri: lb://hmdp-feedback-service
          predicates:
            - Path=/api/feedback/**
        - id: ai-chat-service
          uri: lb://hmdp-ai-chat-service
          predicates:
            - Path=/api/chat/**

hmdp:
  jwt:
    secret: ${HMDP_JWT_SECRET:abcdefghijklmnopqrstuvwxyz123456}
```

---

### Task 3: 创建 user-service 模块

**Files:**
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/HmdpUserApplication.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/dto/Result.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/dto/UserDTO.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/dto/LoginFormDTO.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/entity/User.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/entity/UserInfo.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/mapper/UserMapper.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/mapper/UserInfoMapper.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/utils/PasswordEncoder.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/utils/RegexUtils.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/utils/RegexPatterns.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/utils/SystemConstants.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/utils/UserHolder.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/utils/RedisConstants.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/service/JwtTokenService.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/service/IUserService.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/service/impl/UserServiceImpl.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/service/IUserInfoService.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/service/impl/UserInfoServiceImpl.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/controller/OAuth2Controller.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/java/com/hmdp/user/controller/UserController.java`
- Create: `hmdp-micro/hmdp-user-service/src/main/resources/application.yaml`

- [ ] **Step 1: 创建启动类 `HmdpUserApplication.java`**

```java
package com.hmdp.user;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
@MapperScan("com.hmdp.user.mapper")
public class HmdpUserApplication {
    public static void main(String[] args) {
        SpringApplication.run(HmdpUserApplication.class, args);
    }
}
```

- [ ] **Step 2: 创建 DTO 类**

**`Result.java`** — 与单体项目完全一致：

```java
package com.hmdp.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Result {
    private Boolean success;
    private String errorMsg;
    private Object data;
    private Long total;

    public static Result ok() { return new Result(true, null, null, null); }
    public static Result ok(Object data) { return new Result(true, null, data, null); }
    public static Result ok(List<?> data, Long total) { return new Result(true, null, data, total); }
    public static Result fail(String errorMsg) { return new Result(false, errorMsg, null, null); }
}
```

**`UserDTO.java`**：

```java
package com.hmdp.user.dto;

import lombok.Data;

@Data
public class UserDTO {
    private Long id;
    private String nickName;
    private String icon;
}
```

**`LoginFormDTO.java`**：

```java
package com.hmdp.user.dto;

import lombok.Data;

@Data
public class LoginFormDTO {
    private String phone;
    private String code;
    private String password;
}
```

- [ ] **Step 3: 创建 Entity 类**

**`User.java`**：

```java
package com.hmdp.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("tb_user")
public class User {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String phone;
    private String password;
    private String nickName;
    private String icon;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
```

**`UserInfo.java`**：

```java
package com.hmdp.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("tb_user_info")
public class UserInfo {
    @TableId(value = "user_id", type = IdType.INPUT)
    private Long userId;
    private String city;
    private String introduce;
    private String fans;
    private String followee;
    private Integer gender;
    private LocalDateTime birthday;
    private Integer credits;
    private Integer level;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
```

- [ ] **Step 4: 创建 Mapper 接口**

```java
package com.hmdp.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hmdp.user.entity.User;

public interface UserMapper extends BaseMapper<User> {
}
```

```java
package com.hmdp.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hmdp.user.entity.UserInfo;

public interface UserInfoMapper extends BaseMapper<UserInfo> {
}
```

- [ ] **Step 5: 创建工具类**

**`PasswordEncoder.java`**：

```java
package com.hmdp.user.utils;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;

public class PasswordEncoder {
    public static String encode(String password) {
        return DigestUtil.md5Hex(password);
    }

    public static boolean matches(String rawPassword, String encodedPassword) {
        if (StrUtil.isBlank(rawPassword) || StrUtil.isBlank(encodedPassword)) {
            return false;
        }
        return DigestUtil.md5Hex(rawPassword).equals(encodedPassword);
    }
}
```

**`RegexUtils.java`** 和 **`RegexPatterns.java`** — 从单体项目直接复制。

**`SystemConstants.java`**：

```java
package com.hmdp.user.utils;

public class SystemConstants {
    public static final int MAX_PAGE_SIZE = 10;
}
```

**`UserHolder.java`**：

```java
package com.hmdp.user.utils;

import com.hmdp.user.dto.UserDTO;

public class UserHolder {
    private static final ThreadLocal<UserDTO> tl = new ThreadLocal<>();

    public static void saveUser(UserDTO user) { tl.set(user); }
    public static UserDTO getUser() { return tl.get(); }
    public static void removeUser() { tl.remove(); }
}
```

**`RedisConstants.java`**：

```java
package com.hmdp.user.utils;

public class RedisConstants {
    public static final String LOGIN_CODE_KEY = "login:code:";
    public static final Long LOGIN_CODE_TTL = 2L;
    public static final String JWT_BLACKLIST_KEY = "jwt:blacklist:";
}
```

- [ ] **Step 6: 创建 JwtTokenService**

从单体项目 `/Users/bytedance/go/hmdp/hmdp/src/main/java/com/hmdp/service/JwtTokenService.java` 直接复制，包名改为 `com.hmdp.user.service`，import 中的 `com.hmdp.utils.RedisConstants` 改为 `com.hmdp.user.utils.RedisConstants`，`com.hmdp.dto.UserDTO` 改为 `com.hmdp.user.dto.UserDTO`。

- [ ] **Step 7: 创建 Service 层**

**`IUserService.java`**：

```java
package com.hmdp.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.hmdp.user.dto.LoginFormDTO;
import com.hmdp.user.dto.Result;
import com.hmdp.user.entity.User;

public interface IUserService extends IService<User> {
    Result sendCode(String phone);
    Result login(LoginFormDTO loginForm);
    Result refreshToken();
    Result sign();
    Result signCount();
}
```

**`UserServiceImpl.java`** — 从单体 `UserServiceImpl.java` 复制并适配，主要改动：
- 去掉 `HttpSession` 参数，验证码存入 Redis 即可
- 登录使用 JWT 直接返回 token（不再依赖 session）
- 签到逻辑保持不变

**`IUserInfoService.java`** 和 **`UserInfoServiceImpl.java`** — 使用 MyBatis-Plus 标准实现。

- [ ] **Step 8: 创建 OAuth2Controller**

```java
package com.hmdp.user.controller;

import com.hmdp.user.dto.LoginFormDTO;
import com.hmdp.user.dto.Result;
import com.hmdp.user.dto.UserDTO;
import com.hmdp.user.service.IUserService;
import com.hmdp.user.service.JwtTokenService;
import com.hmdp.user.utils.UserHolder;
import io.jsonwebtoken.Claims;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

@RestController
public class OAuth2Controller {

    @Resource
    private IUserService userService;

    @Resource
    private JwtTokenService jwtTokenService;

    /**
     * 登录获取 JWT（OAuth2 风格）
     */
    @PostMapping("/oauth2/token")
    public Result token(@RequestBody LoginFormDTO loginForm) {
        return userService.login(loginForm);
    }

    /**
     * 校验 Token 并返回用户信息（供其他服务和 Gateway 调用）
     */
    @PostMapping("/oauth2/check_token")
    public Result checkToken(@RequestHeader("Authorization") String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return Result.fail("无效的 token");
        }
        String token = authHeader.substring(7);
        try {
            Claims claims = jwtTokenService.parseValidClaims(token);
            UserDTO userDTO = jwtTokenService.claimsToUserDto(claims);
            return Result.ok(userDTO);
        } catch (Exception e) {
            return Result.fail("token 无效或已过期");
        }
    }
}
```

- [ ] **Step 9: 创建 UserController**

```java
package com.hmdp.user.controller;

import com.hmdp.user.dto.Result;
import com.hmdp.user.dto.UserDTO;
import com.hmdp.user.entity.User;
import com.hmdp.user.entity.UserInfo;
import com.hmdp.user.service.IUserInfoService;
import com.hmdp.user.service.IUserService;
import com.hmdp.user.service.JwtTokenService;
import com.hmdp.user.utils.UserHolder;
import cn.hutool.core.bean.BeanUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

@Slf4j
@RestController
@RequestMapping("/api/user")
public class UserController {

    @Resource
    private IUserService userService;

    @Resource
    private IUserInfoService userInfoService;

    @Resource
    private JwtTokenService jwtTokenService;

    @PostMapping("/code")
    public Result sendCode(@RequestParam("phone") String phone) {
        return userService.sendCode(phone);
    }

    @PostMapping("/logout")
    public Result logout() {
        UserHolder.removeUser();
        return Result.ok();
    }

    @PostMapping("/token/refresh")
    public Result refreshToken() {
        return userService.refreshToken();
    }

    @GetMapping("/me")
    public Result me() {
        UserDTO user = UserHolder.getUser();
        return Result.ok(user);
    }

    @GetMapping("/info/{id}")
    public Result info(@PathVariable("id") Long userId) {
        UserInfo info = userInfoService.getById(userId);
        if (info == null) {
            return Result.ok();
        }
        info.setCreateTime(null);
        info.setUpdateTime(null);
        return Result.ok(info);
    }

    @GetMapping("/{id}")
    public Result queryUserById(@PathVariable("id") Long id) {
        User user = userService.getById(id);
        if (user == null) {
            return Result.ok();
        }
        UserDTO userDTO = BeanUtil.copyProperties(user, UserDTO.class);
        return Result.ok(userDTO);
    }

    @PostMapping("/sign")
    public Result sign() {
        return userService.sign();
    }

    @GetMapping("/sign/count")
    public Result signCount() {
        return userService.signCount();
    }
}
```

- [ ] **Step 10: 创建 user-service 配置文件 `application.yaml`**

```yaml
server:
  port: 8081

spring:
  application:
    name: hmdp-user-service
  datasource:
    driver-class-name: com.mysql.cj.jdbc.Driver
    url: jdbc:mysql://${MYSQL_HOST:127.0.0.1}:3306/hmdp_user?useSSL=false&serverTimezone=UTC
    username: ${MYSQL_USER:root}
    password: ${MYSQL_PASSWORD:root}
  redis:
    host: ${REDIS_HOST:127.0.0.1}
    port: 6379
    password: ${REDIS_PASSWORD:}
    lettuce:
      pool:
        max-active: 10
        max-idle: 10
        min-idle: 1
  cloud:
    nacos:
      discovery:
        server-addr: ${NACOS_SERVER_ADDR:127.0.0.1:8848}

mybatis-plus:
  type-aliases-package: com.hmdp.user.entity
  mapper-locations: classpath*:mapper/**/*.xml

logging:
  level:
    com.hmdp.user: debug

hmdp:
  jwt:
    secret: ${HMDP_JWT_SECRET:abcdefghijklmnopqrstuvwxyz123456}
    expire-minutes: 60
```

---

### Task 4: 创建 feedback-service 模块

**Files:**
- Create: `hmdp-micro/hmdp-feedback-service/src/main/java/com/hmdp/feedback/HmdpFeedbackApplication.java`
- Create: `hmdp-micro/hmdp-feedback-service/src/main/java/com/hmdp/feedback/dto/Result.java`
- Create: `hmdp-micro/hmdp-feedback-service/src/main/java/com/hmdp/feedback/entity/Feedback.java`
- Create: `hmdp-micro/hmdp-feedback-service/src/main/java/com/hmdp/feedback/mapper/FeedbackMapper.java`
- Create: `hmdp-micro/hmdp-feedback-service/src/main/java/com/hmdp/feedback/service/IFeedbackService.java`
- Create: `hmdp-micro/hmdp-feedback-service/src/main/java/com/hmdp/feedback/service/impl/FeedbackServiceImpl.java`
- Create: `hmdp-micro/hmdp-feedback-service/src/main/java/com/hmdp/feedback/controller/FeedbackController.java`
- Create: `hmdp-micro/hmdp-feedback-service/src/main/resources/application.yaml`

- [ ] **Step 1: 创建启动类**

```java
package com.hmdp.feedback;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
@MapperScan("com.hmdp.feedback.mapper")
public class HmdpFeedbackApplication {
    public static void main(String[] args) {
        SpringApplication.run(HmdpFeedbackApplication.class, args);
    }
}
```

- [ ] **Step 2: 创建 DTO、Entity、Mapper、Service**

**`Result.java`** — 与 user-service 中的 `Result.java` 内容一致。

**`Feedback.java`**：

```java
package com.hmdp.feedback.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("tb_feedback")
public class Feedback {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String content;
    private String contactInfo;
    private Integer status;
    private String replyContent;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
```

**`FeedbackMapper.java`**：

```java
package com.hmdp.feedback.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hmdp.feedback.entity.Feedback;

public interface FeedbackMapper extends BaseMapper<Feedback> {
}
```

**`IFeedbackService.java`**：

```java
package com.hmdp.feedback.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.hmdp.feedback.entity.Feedback;

public interface IFeedbackService extends IService<Feedback> {
}
```

**`FeedbackServiceImpl.java`**：

```java
package com.hmdp.feedback.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.feedback.entity.Feedback;
import com.hmdp.feedback.mapper.FeedbackMapper;
import com.hmdp.feedback.service.IFeedbackService;
import org.springframework.stereotype.Service;

@Service
public class FeedbackServiceImpl extends ServiceImpl<FeedbackMapper, Feedback> implements IFeedbackService {
}
```

- [ ] **Step 3: 创建 Controller**

```java
package com.hmdp.feedback.controller;

import com.hmdp.feedback.dto.Result;
import com.hmdp.feedback.entity.Feedback;
import com.hmdp.feedback.service.IFeedbackService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {

    @Resource
    private IFeedbackService feedbackService;

    @PostMapping
    public Result submit(@RequestBody Feedback feedback) {
        feedback.setCreateTime(LocalDateTime.now());
        feedback.setStatus(0);
        feedbackService.save(feedback);
        return Result.ok();
    }

    @GetMapping("/list")
    public Result list(@RequestParam(value = "userId", required = false) Long userId) {
        if (userId != null) {
            return Result.ok(feedbackService.lambdaQuery()
                    .eq(Feedback::getUserId, userId)
                    .list());
        }
        return Result.ok(feedbackService.list());
    }
}
```

- [ ] **Step 4: 创建配置文件 `application.yaml`**

```yaml
server:
  port: 8082

spring:
  application:
    name: hmdp-feedback-service
  datasource:
    driver-class-name: com.mysql.cj.jdbc.Driver
    url: jdbc:mysql://${MYSQL_HOST:127.0.0.1}:3306/hmdp_feedback?useSSL=false&serverTimezone=UTC
    username: ${MYSQL_USER:root}
    password: ${MYSQL_PASSWORD:root}
  cloud:
    nacos:
      discovery:
        server-addr: ${NACOS_SERVER_ADDR:127.0.0.1:8848}

mybatis-plus:
  type-aliases-package: com.hmdp.feedback.entity
  mapper-locations: classpath*:mapper/**/*.xml

logging:
  level:
    com.hmdp.feedback: debug
```

---

### Task 5: 创建 ai-chat-service 模块

**Files:**
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/HmdpAiChatApplication.java`
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/dto/Result.java`
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/dto/ChatRequest.java`
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/controller/AiChatController.java`
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/service/AIChatService.java`
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/store/RedisChatMemoryStore.java`
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/config/LangChain4jConfig.java`
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/config/MCPConfig.java`
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/service/SystemPrompt.java`
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/tools/ShopTools.java`
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/tools/FeedbackTools.java`
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/tools/VoucherTools.java`
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/client/ShopServiceClient.java` (Feign 客户端)
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/java/com/hmdp/aichat/client/FeedbackServiceClient.java` (Feign 客户端)
- Create: `hmdp-micro/hmdp-ai-chat-service/src/main/resources/application.yaml`

- [ ] **Step 1: 创建启动类**

```java
package com.hmdp.aichat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
public class HmdpAiChatApplication {
    public static void main(String[] args) {
        SpringApplication.run(HmdpAiChatApplication.class, args);
    }
}
```

- [ ] **Step 2: 创建 DTO**

**`Result.java`** — 与前面一致。

**`ChatRequest.java`**：

```java
package com.hmdp.aichat.dto;

import lombok.Data;

@Data
public class ChatRequest {
    private String message;
}
```

- [ ] **Step 3: 创建 Feign 客户端**

**`ShopServiceClient.java`**：

```java
package com.hmdp.aichat.client;

import com.hmdp.aichat.dto.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "hmdp-shop-service")
public interface ShopServiceClient {

    @GetMapping("/api/shop/search")
    Result searchShop(@RequestParam("name") String name);
}
```

**`FeedbackServiceClient.java`**：

```java
package com.hmdp.aichat.client;

import com.hmdp.aichat.dto.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "hmdp-feedback-service")
public interface FeedbackServiceClient {

    @PostMapping("/api/feedback")
    Result submitFeedback(@RequestBody String content);
}
```

- [ ] **Step 4: 创建工具类（Tools）**

**`ShopTools.java`** — 从单体复制，但将 `@Resource private IShopService shopService` 替换为 `@Resource private ShopServiceClient shopServiceClient`，调用 Feign 客户端代替直接 Service 调用。

**`FeedbackTools.java`** — 类似的改造。

**`VoucherTools.java`** — 从单体复制，准备 Feign 调用（第二批发货后激活）。

- [ ] **Step 5: 创建配置文件**

```yaml
server:
  port: 8083

spring:
  application:
    name: hmdp-ai-chat-service
  redis:
    host: ${REDIS_HOST:127.0.0.1}
    port: 6379
    password: ${REDIS_PASSWORD:}
  cloud:
    nacos:
      discovery:
        server-addr: ${NACOS_SERVER_ADDR:127.0.0.1:8848}

langchain4j:
  dashscope:
    model-name: ${DASHSCOPE_MODEL:qwen-plus}
    api-key: ${DASHSCOPE_API_KEY:}

amap:
  mcp:
    api-key: ${AMAP_API_KEY:}

logging:
  level:
    com.hmdp.aichat: debug
```

---

### Task 6: 数据库迁移脚本

**Files:**
- Create: `hmdp-micro/k8s/init-databases.sql`

- [ ] **Step 1: 创建数据库初始化脚本**

```sql
-- 创建独立数据库
CREATE DATABASE IF NOT EXISTS hmdp_user   DEFAULT CHARSET utf8mb4;
CREATE DATABASE IF NOT EXISTS hmdp_feedback DEFAULT CHARSET utf8mb4;

-- 用户库表结构
USE hmdp_user;

CREATE TABLE IF NOT EXISTS tb_user (
    id BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '主键',
    phone VARCHAR(11) NOT NULL COMMENT '手机号',
    password VARCHAR(128) DEFAULT '' COMMENT '密码，加密存储',
    nick_name VARCHAR(32) DEFAULT '' COMMENT '昵称，默认是用户名',
    icon VARCHAR(255) DEFAULT '' COMMENT '人物头像',
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY unique_phone (phone)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS tb_user_info (
    user_id BIGINT(20) NOT NULL COMMENT '主键，用户id',
    city VARCHAR(64) DEFAULT '' COMMENT '城市名称',
    introduce VARCHAR(128) DEFAULT '' COMMENT '个人描述',
    fans INT(5) DEFAULT 0 COMMENT '粉丝数量',
    followee INT(5) DEFAULT 0 COMMENT '关注的人数量',
    gender TINYINT(1) DEFAULT 0 COMMENT '性别，0：未知，1：男，2：女',
    birthday DATE DEFAULT NULL COMMENT '生日',
    credits INT(5) DEFAULT 0 COMMENT '积分',
    level TINYINT(1) DEFAULT 0 COMMENT '会员级别，0~9级',
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户详情表';

-- 反馈库表结构
USE hmdp_feedback;

CREATE TABLE IF NOT EXISTS tb_feedback (
    id BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT(20) NOT NULL COMMENT '用户id',
    content TEXT NOT NULL COMMENT '反馈内容',
    contact_info VARCHAR(128) DEFAULT '' COMMENT '联系方式',
    status TINYINT(1) DEFAULT 0 COMMENT '状态：0-待处理，1-已处理',
    reply_content TEXT COMMENT '回复内容',
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='用户反馈表';
```

---

### Task 7: K8s 部署文件

**Files:**
- Create: `hmdp-micro/k8s/nacos-deployment.yaml`
- Create: `hmdp-micro/k8s/gateway-deployment.yaml`
- Create: `hmdp-micro/k8s/user-service-deployment.yaml`
- Create: `hmdp-micro/k8s/feedback-service-deployment.yaml`
- Create: `hmdp-micro/k8s/ai-chat-service-deployment.yaml`

- [ ] **Step 1: 创建 Nacos 部署**

```yaml
apiVersion: v1
kind: Service
metadata:
  name: nacos-server
  labels:
    app: nacos
spec:
  ports:
    - port: 8848
      targetPort: 8848
      name: nacos
  selector:
    app: nacos
---
apiVersion: apps/v1
kind: Deployment
metadata:
  name: nacos
spec:
  replicas: 1
  selector:
    matchLabels:
      app: nacos
  template:
    metadata:
      labels:
        app: nacos
    spec:
      containers:
        - name: nacos
          image: nacos/nacos-server:v2.2.3
          ports:
            - containerPort: 8848
          env:
            - name: MODE
              value: standalone
            - name: PREFER_HOST_MODE
              value: hostname
```

- [ ] **Step 2: 创建 Gateway 部署**

```yaml
apiVersion: v1
kind: Service
metadata:
  name: hmdp-gateway
  labels:
    app: hmdp-gateway
spec:
  type: NodePort
  ports:
    - port: 8080
      targetPort: 8080
      nodePort: 30080
  selector:
    app: hmdp-gateway
---
apiVersion: apps/v1
kind: Deployment
metadata:
  name: hmdp-gateway
spec:
  replicas: 2
  selector:
    matchLabels:
      app: hmdp-gateway
  template:
    metadata:
      labels:
        app: hmdp-gateway
    spec:
      containers:
        - name: gateway
          image: hmdp-gateway:latest
          ports:
            - containerPort: 8080
          env:
            - name: NACOS_SERVER_ADDR
              value: nacos-server:8848
            - name: HMDP_JWT_SECRET
              valueFrom:
                secretKeyRef:
                  name: hmdp-secrets
                  key: jwt-secret
```

- [ ] **Step 3: 创建 user-service 部署**

```yaml
apiVersion: v1
kind: Service
metadata:
  name: hmdp-user-service
  labels:
    app: hmdp-user-service
spec:
  ports:
    - port: 8081
      targetPort: 8081
  selector:
    app: hmdp-user-service
---
apiVersion: apps/v1
kind: Deployment
metadata:
  name: hmdp-user-service
spec:
  replicas: 2
  selector:
    matchLabels:
      app: hmdp-user-service
  template:
    metadata:
      labels:
        app: hmdp-user-service
    spec:
      containers:
        - name: user-service
          image: hmdp-user-service:latest
          ports:
            - containerPort: 8081
          env:
            - name: NACOS_SERVER_ADDR
              value: nacos-server:8848
            - name: MYSQL_HOST
              value: mysql-service
            - name: MYSQL_USER
              value: root
            - name: MYSQL_PASSWORD
              valueFrom:
                secretKeyRef:
                  name: hmdp-secrets
                  key: mysql-password
            - name: REDIS_HOST
              value: redis-service
            - name: REDIS_PASSWORD
              valueFrom:
                secretKeyRef:
                  name: hmdp-secrets
                  key: redis-password
            - name: HMDP_JWT_SECRET
              valueFrom:
                secretKeyRef:
                  name: hmdp-secrets
                  key: jwt-secret
```

- [ ] **Step 4 & 5: 创建 feedback-service 和 ai-chat-service 部署文件** — 类似结构，端口分别为 8082 和 8083，添加各自的环境变量。

---

### Task 8: 编译验证

- [ ] **Step 1: 编译整个项目**

```bash
cd /Users/bytedance/go/hmdp/hmdp/hmdp-micro
mvn clean compile -q
```

Expected: BUILD SUCCESS（各子模块正确依赖解析，无编译错误）

- [ ] **Step 2: 编译打包**

```bash
cd /Users/bytedance/go/hmdp/hmdp/hmdp-micro
mvn clean package -DskipTests -q
```

Expected: 各子模块生成 target/*.jar

---

### Task 9: 端到端验证

- [ ] **Step 1: 启动 Nacos**
- [ ] **Step 2: 创建数据库并导入数据**
- [ ] **Step 3: 启动 user-service**
- [ ] **Step 4: 启动 feedback-service**
- [ ] **Step 5: 启动 ai-chat-service**
- [ ] **Step 6: 启动 Gateway**

验证链路：
1. `POST /oauth2/token` → 获取 JWT
2. `GET /api/user/me`（通过 Gateway）→ 返回用户信息
3. `POST /api/feedback`（通过 Gateway）→ 提交反馈
4. `POST /api/chat`（通过 Gateway）→ AI 对话
