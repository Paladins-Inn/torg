/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.distribution.CountAtBucket;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The request timer exports the SLO buckets of the latency alerts (observability concept: 2 s warning, 3 s).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DcisLatencyBucketsIT {
    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    void httpServerRequestsHaveTheAlertBuckets() {
        CountAtBucket[] buckets = meterRegistry.timer("http.server.requests", "uri", "/probe")
                .takeSnapshot().histogramCounts();

        assertThat(Arrays.stream(buckets).map(bucket -> bucket.bucket(TimeUnit.SECONDS))).contains(2.0, 3.0);
    }
}
