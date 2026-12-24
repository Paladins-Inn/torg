/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.data.repository.DecisionPointRepository;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A decision point that has the id of an uploaded image as its image uses the image (ADR-042, ADR-062), so the image
 * is not deleted when another data object drops it. All ids are synthetic.
 */
class JpaImageReferenceAdapterDecisionPointTest {
    private static final UUID IMAGE = UUID.fromString("00000000-0000-4000-8000-0000000000e2");
    private static final String URL = "/images/" + IMAGE;

    private final OperativeRepository operatives = mock(OperativeRepository.class);
    private final MissionRepository missions = mock(MissionRepository.class);
    private final ReportRepository reports = mock(ReportRepository.class);
    private final NoteToOperativesRepository notes = mock(NoteToOperativesRepository.class);
    private final DecisionPointRepository points = mock(DecisionPointRepository.class);
    private final JpaImageReferenceAdapter adapter = new JpaImageReferenceAdapter(operatives, missions, reports, notes,
            null, points);

    @Test
    void anImageOfADecisionPointIsReferenced() {
        assertThat(adapter.isReferenced(URL)).isFalse();

        when(points.existsByImage(IMAGE)).thenReturn(true);

        assertThat(adapter.isReferenced(URL)).isTrue();
        assertThat(adapter.isReferenced("/images/00000000-0000-4000-8000-0000000000E2")).as("another spelling").isTrue();
    }

    @Test
    void urlsThatAreNoUploadedImageNeverAskTheDecisionPoints() {
        assertThat(adapter.isReferenced("https://images.test.invalid/a.png")).isFalse();
        assertThat(adapter.isReferenced("/images/not-an-id")).isFalse();

        verify(points, never()).existsByImage(any());
    }

    @Test
    void theAdapterWithoutDecisionPointsIgnoresThem() {
        JpaImageReferenceAdapter without = new JpaImageReferenceAdapter(operatives, missions, reports, notes);
        when(points.existsByImage(IMAGE)).thenReturn(true);

        assertThat(without.isReferenced(URL)).isFalse();
    }

    @Test
    void theAdapterNeedsTheRepositoriesOfThePortraitsAndTitleImages() {
        assertThatNullPointerException().isThrownBy(() -> new JpaImageReferenceAdapter(null, missions, reports,
                notes, null, points));
        assertThatNullPointerException().isThrownBy(() -> new JpaImageReferenceAdapter(operatives, null, reports,
                notes, null, points));
        assertThatNullPointerException().isThrownBy(() -> new JpaImageReferenceAdapter(operatives, missions, null,
                notes, null, points));
        assertThatNullPointerException().isThrownBy(() -> new JpaImageReferenceAdapter(operatives, missions, reports,
                null, null, points));
    }
}
