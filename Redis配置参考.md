[//]: # (第一次推送)
# Redis 配置参考（Qiyegongdan · Spring Boot 4.1）


> 本文件为**参考配置**，用于将 Redis 集成进本项目（Spring Boot 4.1 + Spring Security + JPA）。
> 当前项目未使用 Redis，以下为可选改造方案，按需取用。

---

## 一、添加依赖（build.gradle）

```groovy
dependencies {
    // 现有依赖保持不变，新增：
    implementation 'org.springframework.boot:spring-boot-starter-data-redis'
    implementation 'org.apache.commons:commons-pool2'   // Lettuce 连接池
}
```

---

## 二、连接配置（application.properties / application-prod.properties）

```properties
# ===== Redis 连接 =====
spring.data.redis.host=127.0.0.1
spring.data.redis.port=6379
spring.data.redis.password=
spring.data.redis.database=0

# 连接池（Lettuce）
spring.data.redis.lettuce.pool.max-active=16
spring.data.redis.lettuce.pool.max-idle=8
spring.data.redis.lettuce.pool.min-idle=2
spring.data.redis.lettuce.pool.max-wait=3000ms

# 命令/序列化超时
spring.data.redis.timeout=3000ms
spring.data.redis.connect-timeout=3000ms
```

---

## 三、Redis 配置类

```java
package com.example.qiyegongdan.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

@Configuration
public class RedisConfig {

    /**
     * String-key + JSON-value 的通用 RedisTemplate，可注入使用。
     * 例：redisTemplate.opsForValue().set(...) / opsForList() / opsForZSet() 等。
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        // Key / HashKey 使用字符串序列化，避免可读性差
        template.setKeySerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        // Value 使用 JSON 序列化
        GenericJackson2JsonRedisSerializer json = new GenericJackson2JsonRedisSerializer();
        template.setValueSerializer(json);
        template.setHashValueSerializer(json);
        template.afterPropertiesSet();
        return template;
    }
}
```

---

## 四、常用场景示例

### 1. JWT 登出失效（token 黑名单）

```java
@Service
public class TokenBlacklistService {
    private final RedisTemplate<String, Object> redisTemplate;

    public TokenBlacklistService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /** 登出时把 jti 加入黑名单，剩余有效期结束后自动过期删除 */
    public void blacklist(String jti, long ttlSeconds) {
        redisTemplate.opsForValue().set("blacklist:" + jti, "1", Duration.ofSeconds(ttlSeconds));
    }

    public boolean isBlacklisted(String jti) {
        return redisTemplate.hasKey("blacklist:" + jti);
    }
}
```

### 2. 登录失败次数锁定（防暴力破解）

```java
@Service
public class LoginAttemptService {
    private static final int MAX_ATTEMPTS = 5;
    private static final long LOCK_MINUTES = 15;
    private final RedisTemplate<String, Object> redisTemplate;

    public LoginAttemptService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void recordFailure(String key) {            // key = "login:fail:ip:<ip>"
        redisTemplate.opsForValue().increment(key);
        redisTemplate.expire(key, Duration.ofMinutes(LOCK_MINUTES));
    }

    public void clear(String key) {
        redisTemplate.delete(key);
    }

    public boolean isLocked(String key) {
        Object v = redisTemplate.opsForValue().get(key);
        return v != null && Long.parseLong(v.toString()) >= MAX_ATTEMPTS;
    }
}
```

### 3. 登录日志异步化（先入 Redis 队列再批量落库）

- 写入：`redisTemplate.opsForList().rightPush("log:login", loginLogJson)`
- 消费：定时任务 `@Scheduled` 从 `leftPop` 批量取出并同步到 H2/MySQL，降低登录接口延迟。

### 4. 仪表盘统计缓存

- 用 `opsForValue().set(key, data, Duration.ofMinutes(5))` 缓存 `/stats/overview` 结果，减少高频统计对 DB 的压力。

### 5. 工单号自增序列（解决并发撞号）

```java
Long seq = redisTemplate.opsForValue().increment("seq:ticket:" + LocalDate.now());
String ticketNo = "TK-" + LocalDate.now().toString().replace("-", "") + "-" + String.format("%04d", seq);
```

---

## 五、Spring Cache 注解（可选简化方式）

```properties
# 启用 Spring Cache + Redis 作为缓存实现
spring.cache.type=redis
spring.cache.redis.time-to-live=5m
spring.cache.redis.cache-null-values=false
spring.cache.redis.key-prefix=cache:
```

启动类增加 `@EnableCaching`，业务方法加注解：

```java
@Cacheable(cacheNames = "types")
public List<TicketType> listTypes() { ... }

@CacheEvict(cacheNames = "types", allEntries = true)
public TicketType createType(...) { ... }
```

---

## 六、一键启动本地 Redis（Docker 参考）

```bash
docker run -d --name redis \
  -p 6379:6379 \
  -e REDIS_PASSWORD=yourPassword \
  redis:7-alpine
```

（若未设置密码请去掉 `REDIS_PASSWORD` 并在配置中留空 `password=`。）