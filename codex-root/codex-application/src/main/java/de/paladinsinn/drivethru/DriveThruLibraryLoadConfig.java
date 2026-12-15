/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.drivethru;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Configures parallel DriveThruRPG library page loading (ADR-023, amended 2026-12-13).
 *
 * <pre>
 * drivethru:
 *   library:
 *     load:
 *       parallel-requests: 5          # concurrent page requests per library run
 *       max-concurrent-requests: 20   # concurrent page requests across all runs
 *       publisher-ids: []             # royaltyPublisherId filter, empty = disabled
 *       page-retries: 2               # retries of a page after a timeout, connection error, 5xx or 429
 *       page-retry-delay: 20s         # delay before each retry
 * </pre>
 *
 * <p>The retries are declared with {@code @Retryable} on {@link de.paladinsinn.drivethru.client.DriveThruRPGClient}
 * and read the two properties through placeholders; a page that still fails counts as empty and marks the library
 * snapshot incomplete (ADR-023, amendment 2026-12-15).</p>
 */
@Configuration
@EnableConfigurationProperties(DriveThruLibraryLoadConfig.DriveThruLibraryLoadProperties.class)
public class DriveThruLibraryLoadConfig {

    /** Bean name of the shared executor fetching library pages. */
    public static final String PAGE_EXECUTOR = "drivethruPageExecutor";

    static final int DEFAULT_PARALLEL_REQUESTS = 5;
    static final int DEFAULT_MAX_CONCURRENT_REQUESTS = 20;
    static final int DEFAULT_PAGE_RETRIES = 2;
    static final Duration DEFAULT_PAGE_RETRY_DELAY = Duration.ofSeconds(20);

    /**
     * Library loading properties bound from {@code drivethru.library.load}.
     */
    @ConfigurationProperties(prefix = "drivethru.library.load")
    @Getter
    @Setter
    public static class DriveThruLibraryLoadProperties {

        /** Maximum number of concurrent page requests of one library run; values below 1 mean 1. */
        private int parallelRequests = DEFAULT_PARALLEL_REQUESTS;

        /** Maximum number of concurrent page requests across all runs; values below 1 mean 1. */
        private int maxConcurrentRequests = DEFAULT_MAX_CONCURRENT_REQUESTS;

        /** DriveThruRPG {@code royaltyPublisherId} values to keep; empty disables the filter. */
        private List<Integer> publisherIds = new ArrayList<>();

        /** Retries of a library page after a timeout, a connection error, {@code 5xx} or {@code 429}. */
        private int pageRetries = DEFAULT_PAGE_RETRIES;

        /** Delay before each retry of a library page. */
        private Duration pageRetryDelay = DEFAULT_PAGE_RETRY_DELAY;
    }

    /**
     * Shared bounded executor that performs the speculative library page requests of all runs.
     *
     * @param properties library loading properties
     * @return executor with {@code max-concurrent-requests} threads
     */
    @Bean(name = PAGE_EXECUTOR)
    public ThreadPoolTaskExecutor drivethruPageExecutor(final DriveThruLibraryLoadProperties properties) {
        int threads = Math.max(1, properties.getMaxConcurrentRequests());
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(threads);
        executor.setMaxPoolSize(threads);
        executor.setThreadNamePrefix("drivethru-page-");
        executor.setWaitForTasksToCompleteOnShutdown(false);
        return executor;
    }
}
