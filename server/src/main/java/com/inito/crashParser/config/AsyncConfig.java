package com.inito.crashParser.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Sets up the background thread that ingestion runs on.
 * <p>
 * {@link IngestionWorker#process} is annotated with {@code @Async("importExecutor")},
 * which means "run this on the thread pool named importExecutor instead of
 * the request thread". This class defines that pool.
 */
@Configuration // this class contains bean definitions for Spring
@EnableAsync   // turns on support for @Async methods
public class AsyncConfig {

    /**
     * A pool with exactly ONE worker thread.
     * <p>
     * Why one thread? Weekly files must be processed strictly in the order
     * they were uploaded (Week 2 before Week 1 would corrupt issue statuses).
     * With one thread, batches simply wait in a queue and run one by one.
     */
    @Bean("importExecutor") // the name @Async("importExecutor") looks up
    public Executor importExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);      // always keep 1 thread ready
        executor.setMaxPoolSize(1);       // never grow beyond 1 thread
        executor.setThreadNamePrefix("import-worker-"); // appears in logs
        executor.initialize();            // actually start the pool
        return executor;
    }
}
