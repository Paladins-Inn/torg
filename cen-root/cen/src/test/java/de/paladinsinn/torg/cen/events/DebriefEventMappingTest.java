/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.cen.application.port.in.CampaignEventCommand;
import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.TeamMember;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * The events of the debriefs, the team of the reports, and the mission of the briefings as the event catalogue lists
 * them (ADR-065): the mapping keeps the personal debriefs and the confirmed members, and the briefing names its mission
 * as its parent. The data is synthetic.
 */
class DebriefEventMappingTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String ID = "00000000-0000-4000-8000-0000000000d1";
    private static final String BRIEFING = "00000000-0000-4000-8000-0000000000b1";
    private static final String HERO = "00000000-0000-4000-8000-0000000000c1";
    private static final String OTHER = "00000000-0000-4000-8000-0000000000c2";
    private static final DcisEventMapper MAPPER = new DcisEventMapperImpl();

    @Test
    void aDebriefNamesItsBriefingAndKeepsItsPersonalDebriefs() {
        DebriefUpdatedV1 event = JSON.readValue("""
                {"id":"%s","version":3,"created":"2026-12-20T20:00:00Z","briefing":"%s","success":"GOOD",
                 "description":"SYN debrief","ced":"2018-04-03","unknownField":"ignored",
                 "team":[{"operative":"%s","description":"SYN hero","success":"OUTSTANDING"},
                         {"operative":null,"description":"SYN nobody","success":null}]}
                """.formatted(ID, BRIEFING, HERO), DebriefUpdatedV1.class);

        SourceObject source = MAPPER.toSource(event);

        assertThat(source.ref().kind()).isEqualTo(SourceKind.DEBRIEF);
        assertThat(source.parentId()).isEqualTo(UUID.fromString(BRIEFING));
        assertThat(source.summary()).isEqualTo("SYN debrief");
        assertThat(source.outcome()).isEqualTo("GOOD");
        assertThat(source.factions()).as("from the briefing in the ingestion").isEmpty();
        assertThat(source.team()).containsExactly(new TeamMember(UUID.fromString(HERO), "SYN hero", "OUTSTANDING"));
        DebriefCreatedV1 created = new DebriefCreatedV1();
        created.setTeam(null);
        created.setId(UUID.fromString(ID));
        assertThat(MAPPER.toSource(created).team()).isEmpty();
    }

    @Test
    void theDebriefEventsHaveTheTypesOfTheCatalogue() {
        for (Class<?> type : new Class<?>[] {DebriefCreatedV1.class, DebriefUpdatedV1.class, DebriefDeletedV1.class}) {
            CloudEventType annotation = type.getAnnotation(CloudEventType.class);
            assertThat(annotation.value()).isEqualTo("de.paladinsinn.torg." + annotation.routingKey() + ".v1")
                    .startsWith("de.paladinsinn.torg.dcis.debrief.");
        }
    }

    @Test
    void aReportKeepsItsConfirmedMembersOnly() {
        ReportUpdatedV1 event = JSON.readValue("""
                {"id":"%s","version":1,"name":"SYN Report","faction":"delphi-council","success":"GOOD",
                 "team":[{"operative":"%s","status":"CONFIRMED","ownerConsent":true,"description":"SYN hero",
                          "success":"GOOD"},
                         {"operative":"%s","status":"TENTATIVE","description":"SYN other","success":null},
                         {"operative":null,"status":"CONFIRMED"}]}
                """.formatted(ID, HERO, OTHER), ReportUpdatedV1.class);

        assertThat(MAPPER.toSource(event).team())
                .containsExactly(new TeamMember(UUID.fromString(HERO), "SYN hero", "GOOD"));
        ReportCreatedV1 empty = new ReportCreatedV1();
        empty.setId(UUID.fromString(ID));
        empty.setTeam(null);
        assertThat(MAPPER.toSource(empty).team()).isEmpty();
    }

    @Test
    void aBriefingNamesItsMissionAsItsParent() {
        BriefingUpdatedV1 event = JSON.readValue("""
                {"id":"%s","version":1,"mission":"%s","faction":"delphi-council"}
                """.formatted(BRIEFING, ID), BriefingUpdatedV1.class);

        assertThat(MAPPER.toSource(event).parentId()).isEqualTo(UUID.fromString(ID));
    }

    @Test
    void theListenerHandsADebriefToTheIngestion() {
        SourceEventCommand ingestion = mock(SourceEventCommand.class);
        DebriefDeletedV1 event = new DebriefDeletedV1();
        event.setId(UUID.fromString(ID));

        new DcisEventListener(ingestion, mock(CampaignEventCommand.class), MAPPER).on(event);

        verify(ingestion).ingest(argThat(source -> source.ref().kind() == SourceKind.DEBRIEF));
    }
}
