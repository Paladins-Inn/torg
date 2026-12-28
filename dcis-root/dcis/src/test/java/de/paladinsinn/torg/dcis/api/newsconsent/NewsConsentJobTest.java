/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.newsconsent;

import de.paladinsinn.torg.dcis.api.configuration.NewsConsentConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceCommand;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentRepeatCommand;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/** The jobs of the consents (ADR-041): a failure of one item stops neither the others nor the next run. */
@ExtendWith(OutputCaptureExtension.class)
class NewsConsentJobTest {
    private static final UUID FIRST = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID SECOND = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID THIRD = UUID.fromString("00000000-0000-4000-8000-000000000003");

    @Test
    void theOthersAreProcessedAnywayAndTheNextRunTriesAgain(final CapturedOutput output) {
        List<UUID> open = new ArrayList<>(List.of(FIRST, SECOND, THIRD));
        List<UUID> broken = new ArrayList<>(List.of(SECOND));
        NewsConsentJob job = new NewsConsentJob("test", () -> List.copyOf(open), id -> {
            if (broken.contains(id)) {
                throw new IllegalStateException("SYN secret");
            }
            return !THIRD.equals(id) && open.remove(id);
        });
        assertThat(job.runOnce()).isEqualTo(new NewsConsentJob.Result(3, 1, 1));
        assertThat(output).contains("item=" + SECOND).doesNotContain("SYN secret");
        broken.clear();
        job.run();
        assertThat(open).containsExactly(THIRD);
    }

    @Test
    void aFailedSearchWaitsForTheNextRun() {
        NewsConsentJob job = new NewsConsentJob("test", () -> {
            throw new IllegalStateException("synthetic failure");
        }, id -> true);
        assertThat(job.runOnce()).isEqualTo(new NewsConsentJob.Result(0, 0, 0));
    }

    @Test
    void theSchedulesRunAndStop() {
        NewsConsentConfiguration configuration = new NewsConsentConfiguration();
        NewsConsentProperties properties = new NewsConsentProperties();
        assertThat(properties.getRepeat().getInterval()).isEqualTo(Duration.ofHours(2));
        assertThat(properties.getRepeat().getDuration()).isEqualTo(Duration.ofHours(24));
        properties.getRepeat().setCheck(Duration.ofMillis(20));
        NewsConsentRepeatCommand repeats = mock(NewsConsentRepeatCommand.class);
        NewsConsentEvidenceCommand evidences = mock(NewsConsentEvidenceCommand.class);
        NewsConsentSchedule repeat = configuration.newsConsentRepeatSchedule(
                configuration.newsConsentRepeatJob(repeats), properties);
        NewsConsentSchedule deletion = configuration.newsConsentEvidenceDeletionSchedule(
                configuration.newsConsentEvidenceDeletionJob(evidences), properties);
        verify(repeats, timeout(5000).atLeastOnce()).findDue();
        for (NewsConsentSchedule schedule : List.of(repeat, deletion)) {
            assertThat(schedule.isRunning()).isTrue();
            schedule.close();
            assertThat(schedule.isRunning()).isFalse();
        }
    }
}
