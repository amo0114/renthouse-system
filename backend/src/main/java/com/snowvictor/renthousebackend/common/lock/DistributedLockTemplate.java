package com.snowvictor.renthousebackend.common.lock;

import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 分布式锁模板
 *
 * <p>提供统一的分布式锁操作接口，避免重复的锁获取/释放代码
 *
 * <p>使用示例：
 * <pre>
 * // 无返回值
 * lockTemplate.executeWithLock("lock:key", Duration.ofSeconds(5), Duration.ofSeconds(10), () -> {
 *     // 业务逻辑
 * });
 *
 * // 有返回值
 * String result = lockTemplate.executeWithLock("lock:key", Duration.ofSeconds(5), Duration.ofSeconds(10), () -> {
 *     return "result";
 * });
 * </pre>
 *
 * @author MoYuan
 * @since 2026-03-27
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DistributedLockTemplate {

    private final RedissonClient redissonClient;

    /**
     * 在分布式锁保护下执行操作（有返回值）
     *
     * @param lockKey  锁的key
     * @param waitTime 等待获取锁的最大时间
     * @param leaseTime 锁的持有时间
     * @param action   要执行的操作
     * @param <T>      返回值类型
     * @return 操作的返回值
     * @throws BusinessException 获取锁失败或操作执行异常
     */
    public <T> T executeWithLock(String lockKey, Duration waitTime, Duration leaseTime, Supplier<T> action) {
        RLock lock = redissonClient.getLock(lockKey);
        try {
            if (lock.tryLock(waitTime.toMillis(), leaseTime.toMillis(), TimeUnit.MILLISECONDS)) {
                return action.get();
            }
            log.warn("获取分布式锁超时: lockKey={}", lockKey);
            throw new BusinessException(ResultCode.SYSTEM_BUSY);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("获取分布式锁被中断: lockKey={}", lockKey, e);
            throw new BusinessException(ResultCode.SYSTEM_ERROR);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 在分布式锁保护下执行操作（无返回值）
     *
     * @param lockKey   锁的key
     * @param waitTime  等待获取锁的最大时间
     * @param leaseTime 锁的持有时间
     * @param action    要执行的操作
     * @throws BusinessException 获取锁失败或操作执行异常
     */
    public void executeWithLock(String lockKey, Duration waitTime, Duration leaseTime, Runnable action) {
        executeWithLock(lockKey, waitTime, leaseTime, () -> {
            action.run();
            return null;
        });
    }

    /**
     * 在分布式锁保护下执行操作（使用默认时间参数，有返回值）
     * 默认等待时间 5 秒，持有时间 10 秒
     *
     * @param lockKey 锁的key
     * @param action  要执行的操作
     * @param <T>     返回值类型
     * @return 操作的返回值
     */
    public <T> T executeWithLock(String lockKey, Supplier<T> action) {
        return executeWithLock(lockKey, Duration.ofSeconds(5), Duration.ofSeconds(10), action);
    }

    /**
     * 在分布式锁保护下执行操作（使用默认时间参数，无返回值）
     * 默认等待时间 5 秒，持有时间 10 秒
     *
     * @param lockKey 锁的key
     * @param action  要执行的操作
     */
    public void executeWithLock(String lockKey, Runnable action) {
        executeWithLock(lockKey, Duration.ofSeconds(5), Duration.ofSeconds(10), action);
    }
}
