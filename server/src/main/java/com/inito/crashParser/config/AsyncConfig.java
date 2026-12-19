package com.inito.crashParser.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Defines the single-threaded "importExecutor" pool used by @Async workers.
 * One thread guarantees batches run sequentially in upload order.
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    /**
     * Creates the one-thread executor that @Async("importExecutor") runs on.
     * A single thread means queued batches wait and run one by one.
     */
    @Bean("importExecutor")
    public Executor importExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setThreadNamePrefix("import-worker-");
        executor.initialize();
        return executor;
    }
}
