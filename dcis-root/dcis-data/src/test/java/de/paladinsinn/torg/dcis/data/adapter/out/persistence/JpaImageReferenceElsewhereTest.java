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

import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Whether anything besides one operative uses an image (ADR-042). */
class JpaImageReferenceElsewhereTest {
    private static final UUID OPERATIVE = UUID.fromString("00000000-0000-4000-8000-0000000000e4");
    private static final String IMAGE = "/images/" + UUID.fromString("0c000000-0000-4000-8000-0000000000ab");

    private final OperativeRepository operatives = mock(OperativeRepository.class);
    private final MissionRepository missions = mock(MissionRepository.class);
    private final JpaImageReferenceAdapter adapter = new JpaImageReferenceAdapter(operatives, missions,
            mock(ReportRepository.class), mock(NoteToOperativesRepository.class));

    @Test
    void thePortraitOfTheOperativeItselfDoesNotCount() {
        when(operatives.existsByPortraitUrlIgnoreCase(IMAGE)).thenReturn(true);

        assertThat(adapter.isReferenced(IMAGE)).isTrue();
        assertThat(adapter.isReferencedElsewhere(IMAGE, OPERATIVE)).isFalse();
        assertThat(adapter.isReferencedElsewhere(null, OPERATIVE)).isFalse();
    }

    @Test
    void anotherOperativeAndAnotherKindOfObjectCount() {
        when(operatives.existsByPortraitUrlIgnoreCaseAndIdNot(IMAGE, OPERATIVE)).thenReturn(true);
        assertThat(adapter.isReferencedElsewhere("/images/" + IMAGE.substring(8).toUpperCase(Locale.ROOT), OPERATIVE))
                .isTrue();

        when(operatives.existsByPortraitUrlIgnoreCaseAndIdNot(IMAGE, OPERATIVE)).thenReturn(false);
        when(missions.existsByImageUrlIgnoreCase(IMAGE)).thenReturn(true);
        assertThat(adapter.isReferencedElsewhere(IMAGE, OPERATIVE)).isTrue();
    }
}
