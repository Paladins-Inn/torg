/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.application.image.RemoteImageImport;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The image form of a faction offers the URL of another website only while the shared image import is enabled
 * (ADR-042). All names are synthetic.
 */
class FactionImageViewMapperImportTest {
    private final MessageLocalizer t = TestLocalizer.create();
    private final Frame frame = new Frame(t, "/ctx", "syn-faction", new Brand("DCIS", null), List.of(), List.of(), true,
            true, "orga", null, "/ctx/factions", List.of());
    private final Faction faction = Faction.builder().id(UUID.randomUUID()).slug("syn-faction").name("SYN").build();

    @Test
    void theFormFollowsTheSwitchOfTheSharedImport() {
        HistoryQuery history = mock(HistoryQuery.class);

        assertThat(new FactionImageViewMapper(t, history, Optional.<RemoteImageImport>of(url -> new byte[0]))
                .form(frame, faction, Map.of(), "SYN", null, "SYN").urlImport()).isTrue();
        assertThat(new FactionImageViewMapper(t, history, Optional.<RemoteImageImport>empty())
                .form(frame, faction, Map.of(), "SYN", null, "SYN").urlImport()).isFalse();
    }
}
