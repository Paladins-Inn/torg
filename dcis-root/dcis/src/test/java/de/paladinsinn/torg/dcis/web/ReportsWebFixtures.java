/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.ReportSuccess;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.CsrfViewModel;
import de.paladinsinn.torg.dcis.web.model.Frame;

import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Synthetic data and collaborators of the tests of the report and note pages. */
final class ReportsWebFixtures {
    static final String HOME = "delphi-council";
    static final String OTHER = "tpi";
    static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 1, 10, 30, 0, 0, ZoneOffset.UTC);
    static final UUID REPORT_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    static final UUID NOTE_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    static final UUID OWN_ID = UUID.fromString("33333333-3333-4333-8333-333333333333");
    static final UUID FOREIGN_ID = UUID.fromString("44444444-4444-4444-8444-444444444444");
    static final UUID ORGA_ID = UUID.fromString("90000000-0000-4000-8000-000000000011");
    static final UUID COMMANDER_ID = UUID.fromString("90000000-0000-4000-8000-000000000003");
    static final UUID HANDLER_ID = UUID.fromString("90000000-0000-4000-8000-000000000001");
    static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"), ORGA_ID);
    static final OperativeCaller COMMANDER = new OperativeCaller("commander", Set.of("COMMANDER"), COMMANDER_ID);
    static final OperativeCaller HANDLER = new OperativeCaller("handler", Set.of("HANDLER"), HANDLER_ID);

    private ReportsWebFixtures() {
        // utility class
    }

    static MessageLocalizer localizer() {
        return TestLocalizer.create();
    }

    static TorgI18nProperties properties() {
        TorgI18nProperties properties = new TorgI18nProperties();
        properties.setTimeZone(java.time.ZoneId.of("UTC"));
        return properties;
    }

    static Factions factions() {
        CatalogReferencePort catalog = mock(CatalogReferencePort.class);
        when(catalog.factions()).thenReturn(List.of(HOME, OTHER));
        when(catalog.cosms()).thenReturn(List.of("core-earth", "tharkold"));
        return new Factions(catalog, HOME);
    }

    static HistoryQuery history() {
        HistoryQuery history = mock(HistoryQuery.class);
        for (HistoryOwnerType type : List.of(HistoryOwnerType.REPORT, HistoryOwnerType.NOTE_TO_OPERATIVE)) {
            when(history.defaultText(type, HistoryAction.CREATED)).thenReturn("Created entry");
            when(history.defaultText(type, HistoryAction.MODIFIED)).thenReturn("Modified entry");
        }
        return history;
    }

    static Frame frame(final MessageLocalizer t, final boolean withCsrf) {
        return new Frame(t, "/ctx", HOME, new Brand("DCIS", null), List.of(), List.of(), true, true, "orga",
                withCsrf ? new CsrfViewModel("_csrf", "X-CSRF-TOKEN", "token-1") : null, "/ctx/reports", List.of());
    }

    static NoteToOperatives note() {
        return NoteToOperatives.builder().id(NOTE_ID).version(3).created(NOW).modified(NOW).name("Rumour <b>")
                .faction(HOME).faction(OTHER).description("Heard <script>x()</script> at the docks")
                .internalNote("Secret plan").publishDate(NOW).start(NOW).period(Period.ofMonths(1)).build();
    }

    static Report report(final OperativeReportDebrief... team) {
        Report.ReportBuilder builder = Report.builder().id(REPORT_ID).version(2).created(NOW).modified(NOW)
                .name("Raid <i>on</i> docks").commander(COMMANDER_ID).commanderName("commander").faction(HOME).note(NOTE_ID).date(NOW)
                .success(ReportSuccess.GOOD);
        for (OperativeReportDebrief member : team) {
            builder.member(member);
        }
        return builder.build();
    }

    static OperativeReportDebrief member(final UUID operative, final ParticipationStatus status) {
        return OperativeReportDebrief.builder().operative(operative).status(status).build();
    }

    static ParticipantTile tile(final UUID operative, final ParticipationStatus status, final boolean crossFaction) {
        return new ParticipantTile(operative, "Agent " + operative.toString().substring(0, 2), crossFaction ? OTHER
                : HOME, "core-earth", "Spy", "https://example.org/p.png", ClearanceLevel.ALPHA, status,
                crossFaction, false);
    }

    static Operative operative(final UUID id, final String name, final boolean retired) {
        Operative.OperativeBuilder builder = Operative.builder().id(id).name(name).owner(HANDLER_ID)
                .faction(HOME).created(NOW).modified(NOW);
        return retired ? builder.deleted(NOW).build() : builder.build();
    }
}
