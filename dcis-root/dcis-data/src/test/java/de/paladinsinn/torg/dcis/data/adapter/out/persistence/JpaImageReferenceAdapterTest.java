/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.OperativeRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * An image url is in use while an operative has it as portrait or a mission, a report, or a note to operatives as
 * title image (ADR-042). All urls are synthetic.
 */
class JpaImageReferenceAdapterTest {
    private static final String URL = "/images/00000000-0000-4000-8000-0000000000e1";

    private final OperativeRepository operatives = mock(OperativeRepository.class);
    private final MissionRepository missions = mock(MissionRepository.class);
    private final ReportRepository reports = mock(ReportRepository.class);
    private final NoteToOperativesRepository notes = mock(NoteToOperativesRepository.class);
    private final JpaImageReferenceAdapter adapter = new JpaImageReferenceAdapter(operatives, missions, reports, notes);

    @Test
    void anUnusedImageIsNotReferencedAndNullNeverIs() {
        assertThat(adapter.isReferenced(URL)).isFalse();
        assertThat(adapter.isReferenced(null)).isFalse();
    }

    @Test
    void eachKindOfDataObjectCountsAsAReference() {
        when(operatives.existsByPortraitUrlIgnoreCase(URL)).thenReturn(true);
        assertThat(adapter.isReferenced(URL)).as("a portrait").isTrue();

        when(operatives.existsByPortraitUrlIgnoreCase(URL)).thenReturn(false);
        when(missions.existsByImageUrlIgnoreCase(URL)).thenReturn(true);
        assertThat(adapter.isReferenced(URL)).as("a mission").isTrue();

        when(missions.existsByImageUrlIgnoreCase(URL)).thenReturn(false);
        when(reports.existsByImageUrlIgnoreCase(URL)).thenReturn(true);
        assertThat(adapter.isReferenced(URL)).as("a report").isTrue();

        when(reports.existsByImageUrlIgnoreCase(URL)).thenReturn(false);
        when(notes.existsByImageUrlIgnoreCase(URL)).thenReturn(true);
        assertThat(adapter.isReferenced(URL)).as("a note").isTrue();
    }

    @Test
    void anotherSpellingOfAnUploadedImageIsQueriedInTheCanonicalForm() {
        when(reports.existsByImageUrlIgnoreCase(URL)).thenReturn(true);

        assertThat(adapter.isReferenced("/images/00000000-0000-4000-8000-0000000000E1")).isTrue();
    }

    @Test
    void theAdapterNeedsAllRepositories() {
        assertThatNullPointerException().isThrownBy(() -> new JpaImageReferenceAdapter(null, missions, reports, notes));
        assertThatNullPointerException().isThrownBy(() -> new JpaImageReferenceAdapter(operatives, null, reports, notes));
        assertThatNullPointerException().isThrownBy(() -> new JpaImageReferenceAdapter(operatives, missions, null, notes));
        assertThatNullPointerException().isThrownBy(() -> new JpaImageReferenceAdapter(operatives, missions, reports,
                null));
        verifyNoInteractions(operatives);
    }
}
