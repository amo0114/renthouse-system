package com.snowvictor.renthousebackend.common.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Slf4j
@EnableAsync
@Configuration
public class AsyncThreadPoolConfig {

    /**
     * 适合“浏览历史、统计、非关键副作用任务”的线程池
     */
    @Bean(name = "bizAsyncExecutor")
    public Executor bizAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();

        // 核心线程数：平时常驻，建议 2~4
        executor.setCorePoolSize(4);

        // 最大线程数：突发时顶一下，建议 8~16
        executor.setMaxPoolSize(12);

        // 队列容量：有限队列防止内存爆；浏览历史允许丢，别堆太大
        executor.setQueueCapacity(2000);

        // 线程空闲回收时间
        executor.setKeepAliveSeconds(60);

        // 线程名前缀，方便排查
        executor.setThreadNamePrefix("biz-async-");

        // 拒绝策略：CallerRuns = 队列满时由调用线程执行（会稍微影响响应，但保证不丢）
        // 如果你更倾向“绝不影响详情接口”，改成 AbortPolicy 并在调用处 try/catch 丢弃即可
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());

        // 优雅停机：等任务执行完再关
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(15);

        executor.initialize();
        return executor;
    }
}
