package com.snowvictor.renthousebackend.modules.ai.ratelimit;

import cn.dev33.satoken.stp.StpUtil;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.modules.ai.observability.AiMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/**
 * AI 限流 AOP：
 * <ul>
 *   <li>QPS：Redis + Lua 脚本原子 INCR，窗口 1s，超限抛 {@link BusinessException}({@link ResultCode#AI_RATE_LIMITED})</li>
 *   <li>日 Token：前置校验当天已累计 token 数，超 dailyTokens 抛 {@link ResultCode#AI_QUOTA_EXCEEDED}</li>
 * </ul>
 * <p>
 * Token 累计值由 {@code AiTokenUsageService} 在模型返回后写入 Redis key
 * {@code rent:ai:quota:tokens:{userId}:{yyyyMMdd}}（TTL 48h）。
 * </p>
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AiRateLimitAspect {

    private static final String KEY_QPS_PREFIX = "rent:ai:ratelimit:qps:";
    private static final String KEY_TOKEN_PREFIX = "rent:ai:quota:tokens:";

    private static final DefaultRedisScript<Long> QPS_SCRIPT = new DefaultRedisScript<>(
            """
            local current = redis.call('INCR', KEYS[1])
            if current == 1 then
                redis.call('EXPIRE', KEYS[1], 1)
            end
            return current
            """, Long.class);

    private final StringRedisTemplate stringRedisTemplate;
    private final AiRateLimitProperties properties;
    private final AiMetrics aiMetrics;

    @Around("@annotation(limit)")
    public Object around(ProceedingJoinPoint pjp, AiRateLimit limit) throws Throwable {
        Long userId = currentUserIdOrNull();
        if (userId == null) {
            return pjp.proceed();
        }
        if (limit.qpsCheck()) {
            checkQps(userId);
        }
        if (limit.tokenCheck()) {
            checkDailyTokens(userId);
        }
        return pjp.proceed();
    }

    private void checkQps(Long userId) {
        String key = KEY_QPS_PREFIX + userId;
        Long count = stringRedisTemplate.execute(QPS_SCRIPT, List.of(key));
        if (count != null && count > properties.getQps()) {
            aiMetrics.incQuotaRejected("qps");
            throw new BusinessException(ResultCode.AI_RATE_LIMITED);
        }
    }

    private void checkDailyTokens(Long userId) {
        String key = tokenKey(userId);
        String val = stringRedisTemplate.opsForValue().get(key);
        long used = val == null ? 0L : Long.parseLong(val);
        if (used >= properties.getDailyTokens()) {
            aiMetrics.incQuotaRejected("daily_tokens");
            throw new BusinessException(ResultCode.AI_QUOTA_EXCEEDED);
        }
    }

    private static Long currentUserIdOrNull() {
        try {
            if (!StpUtil.isLogin()) return null;
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }

    /** 公开给 TokenUsageService 统一构造 key */
    public static String tokenKey(Long userId) {
        return KEY_TOKEN_PREFIX + userId + ":" + LocalDate.now();
    }

    public static Duration tokenKeyTtl() {
        return Duration.ofHours(48);
    }
}
