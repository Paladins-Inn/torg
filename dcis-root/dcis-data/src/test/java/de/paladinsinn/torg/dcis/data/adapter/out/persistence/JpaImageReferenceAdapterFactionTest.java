/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.data.repository.FactionRepository;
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
 * A faction that has an uploaded image as logo, favicon, or symbol image uses the image (ADR-042, ADR-043), so a
 * change of another data object never deletes it. All ids are synthetic.
 */
class JpaImageReferenceAdapterFactionTest {
    private static final UUID IMAGE = UUID.fromString("00000000-0000-4000-8000-0000000001e1");

    private final OperativeRepository operatives = mock(OperativeRepository.class);
    private final MissionRepository missions = mock(MissionRepository.class);
    private final ReportRepository reports = mock(ReportRepository.class);
    private final NoteToOperativesRepository notes = mock(NoteToOperativesRepository.class);
    private final FactionRepository factions = mock(FactionRepository.class);
    private final JpaImageReferenceAdapter adapter = new JpaImageReferenceAdapter(operatives, missions, reports, notes,
            factions);

    @Test
    void aFactionImageIsAReferenceInAnySpellingOfTheCase() {
        when(factions.usesImage(IMAGE)).thenReturn(true);

        assertThat(adapter.isReferenced("/images/" + IMAGE)).isTrue();
        assertThat(adapter.isReferenced("/images/" + IMAGE.toString().toUpperCase())).isTrue();
    }

    @Test
    void anUnusedImageOrAnExternalUrlIsNoFactionReference() {
        assertThat(adapter.isReferenced("/images/" + IMAGE)).isFalse();
        assertThat(adapter.isReferenced("https://example.org/a.png")).isFalse();
        assertThat(adapter.isReferenced("/images/not-a-uuid")).isFalse();
        verify(factions).usesImage(IMAGE);
    }

    @Test
    void withoutTheFactionsOnlyTheOtherDataObjectsCount() {
        JpaImageReferenceAdapter without = new JpaImageReferenceAdapter(operatives, missions, reports, notes, null);

        assertThat(without.isReferenced("/images/" + IMAGE)).isFalse();
        verify(factions, never()).usesImage(any());
    }

    @Test
    void theOtherRepositoriesAreRequired() {
        assertThatNullPointerException().isThrownBy(() -> new JpaImageReferenceAdapter(null, missions, reports, notes,
                factions));
        assertThatNullPointerException().isThrownBy(() -> new JpaImageReferenceAdapter(operatives, null, reports,
                notes, factions));
        assertThatNullPointerException().isThrownBy(() -> new JpaImageReferenceAdapter(operatives, missions, null,
                notes, factions));
        assertThatNullPointerException().isThrownBy(() -> new JpaImageReferenceAdapter(operatives, missions, reports,
                null, factions));
    }
}
