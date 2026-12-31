/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.domain.event.BriefingEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The toast of a change of the handler blocks of a briefing (ADR-024, ADR-056), translated into every language.
 */
class ActionToastHandlerBlockTest {
    private static final UUID ACTOR = UUID.fromString("0a000000-0000-4000-8000-00000000000a");

    @ParameterizedTest
    @EnumSource(value = HistoryAction.class, names = {"HANDLER_BLOCKED", "HANDLER_UNBLOCKED"})
    void aChangeOfTheHandlerBlocksShowsItsToast(final HistoryAction action) throws IOException {
        BriefingEvent event = new BriefingEvent(DcisChange.NOTED, mock(Briefing.class), EventHistory.of(ACTOR, null,
                EventHistoryEntry.of(HistoryOwnerType.BRIEFING, UUID.randomUUID(), HistoryType.PRIVATE, action.key(),
                        false)));

        assertThat(ActionToastListener.code(event)).contains("briefing-handler-blocks-saved");
        for (String bundle : List.of("messages", "messages_de", "messages_fr", "messages_es")) {
            Properties texts = new Properties();
            try (var reader = new InputStreamReader(ActionToastHandlerBlockTest.class
                    .getResourceAsStream("/i18n/" + bundle + ".properties"), StandardCharsets.UTF_8)) {
                texts.load(reader);
            }
            assertThat(texts.getProperty("notice.briefing-handler-blocks-saved")).as(bundle).endsWith(".");
        }
    }
}
