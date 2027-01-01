/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.ActivityView;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.BriefingTileView;
import de.paladinsinn.torg.dcis.web.model.CosmBadge;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.ParticipantView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The tiles of participants, briefings, and activities that several pages share.
 */
class TileViewMapperTest {
    private static final UUID COMMANDER = UUID.fromString("90000000-0000-4000-8000-000000000003");
    private static final UUID ID = UUID.fromString("a3f10000-0000-4000-8000-000000000001");
    private static final UUID MISSION = UUID.fromString("a3f10000-0000-4000-8000-000000000002");
    private static final OffsetDateTime DATE = OffsetDateTime.of(2026, 3, 14, 18, 30, 0, 0, ZoneOffset.UTC);

    private final MessageLocalizer t = TestLocalizer.create();
    private final TileViewMapper mapper = new TileViewMapper(t);
    private final Frame frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(),
            true, false, "user", null, "/ctx/briefings", List.of());

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static ParticipantTile participant(final String portrait, final ParticipationStatus status,
                                               final boolean crossFaction, final boolean retired) {
        return new ParticipantTile(ID, "Invented Operative", "delphi-council", "tharkold", "Tester", portrait,
                ClearanceLevel.BETA, status, crossFaction, retired);
    }

    private static Activity activity(final ActivityType type, final ParticipationStatus status, final String success,
                                     final boolean crossFaction, final OffsetDateTime deleted) {
        return new Activity(type, ID, "Invented Mission", "delphi-council", DATE, "Invented Place", status,
                crossFaction, success, deleted, null);
    }

    private static Briefing briefing(final UUID commander, final String commanderName, final boolean deleted) {
        return Briefing.builder().id(ID).mission(MISSION).faction("delphi-council").commander(commander)
                .commanderName(commanderName).date(DATE).location("Invented Place").deleted(deleted ? DATE : null)
                .build();
    }

    @Test
    void theCrossFactionHintOfAnActivityNamesTheFactionOfTheActivity() {
        // the hint names the faction of the activity (not of the operative), in every language
        assertThat(t.text("activity.cross-faction", "Delphi Council")).isEqualTo("Activity of the faction Delphi Council");
        LocaleContextHolder.setLocale(Locale.GERMAN);
        assertThat(t.text("activity.cross-faction", "Delphi-Rat")).isEqualTo("Aktivität der Fraktion Delphi-Rat");
    }

    @Test
    void theParticipantTileLinksTheOperativeAndResolvesTheImagePortrait() {
        ParticipantView view = mapper.participant(frame,
                participant("/images/abc", ParticipationStatus.CONFIRMED, true, true));

        assertThat(view.url()).isEqualTo("/ctx/operative/" + ID);
        assertThat(view.name()).isEqualTo("Invented Operative");
        assertThat(view.portraitSrc()).isEqualTo("/ctx/images/abc");
        assertThat(view.clearance()).isEqualTo(ClearanceLevel.BETA.getSymbol() + " - " + t.label("clearance", "beta"));
        assertThat(view.cosm()).isEqualTo(CosmBadge.of("tharkold", t.label("cosm", "tharkold")));
        assertThat(view.occupation()).isEqualTo("Tester");
        assertThat(view.statusLabel()).isEqualTo(t.text("participation.confirmed"));
        assertThat(view.statusCss()).isEqualTo("badge text-bg-success");
        assertThat(view.crossFaction()).isTrue();
        assertThat(view.factionLabel()).isEqualTo(t.label("faction", "delphi-council"));
        assertThat(view.retired()).isTrue();
    }

    @Test
    void theParticipantTileKeepsExternalPortraitsAndMissingOnes() {
        assertThat(mapper.participant(frame, participant("https://example.org/p.png", ParticipationStatus.TENTATIVE,
                false, false)).portraitSrc()).isEqualTo("https://example.org/p.png");
        ParticipantView none = mapper.participant(frame, participant(null, ParticipationStatus.TENTATIVE, false, false));
        assertThat(none.portraitSrc()).isNull();
        assertThat(none.statusCss()).isEqualTo("badge text-bg-warning");
        assertThat(none.crossFaction()).isFalse();
        assertThat(none.retired()).isFalse();
    }

    @Test
    void theActivityTileOfABriefingShowsTheStatus() {
        ActivityView view = mapper.activity(frame,
                activity(ActivityType.BRIEFING, ParticipationStatus.DECLINED, "GOOD", true, null));

        assertThat(view.type()).isEqualTo("briefing");
        assertThat(view.typeLabel()).isEqualTo(t.text("activity.type.briefing"));
        assertThat(view.url()).isEqualTo("/ctx/briefings/" + ID);
        assertThat(view.name()).isEqualTo("Invented Mission");
        assertThat(view.date()).isEqualTo(t.date(DATE));
        assertThat(view.location()).isEqualTo("Invented Place");
        assertThat(view.statusLabel()).isEqualTo(t.text("participation.declined"));
        assertThat(view.statusCss()).isEqualTo("badge text-bg-danger");
        assertThat(view.successLabel()).isEqualTo(t.label("success", "good"));
        assertThat(view.factionLabel()).isEqualTo(t.label("faction", "delphi-council"));
        assertThat(view.crossFaction()).isTrue();
        assertThat(view.deleted()).isFalse();
    }

    @Test
    void theActivityTileOfAReportMayLackStatusAndSuccess() {
        ActivityView view = mapper.activity(frame, activity(ActivityType.REPORT, null, null, false, DATE));

        assertThat(view.type()).isEqualTo("report");
        assertThat(view.typeLabel()).isEqualTo(t.text("activity.type.report"));
        assertThat(view.url()).isEqualTo("/ctx/reports/" + ID);
        assertThat(view.statusLabel()).isNull();
        assertThat(view.statusCss()).isNull();
        assertThat(view.successLabel()).isNull();
        assertThat(view.crossFaction()).isFalse();
        assertThat(view.deleted()).isTrue();
    }

    @Test
    void theActivityTileCarriesTheRatingAndTheStartFormOfAnArbitrationIfAllowed() {
        UUID debrief = UUID.fromString("a3f10000-0000-4000-8000-000000000003");
        Activity rated = new Activity(ActivityType.BRIEFING, ID, "Invented Mission", "delphi-council", DATE, null,
                ParticipationStatus.CONFIRMED, false, "FAILED", "SYN rating", ArbitrationSubject.debrief(debrief), null, null);
        Activity report = new Activity(ActivityType.REPORT, ID, "Invented Report", "delphi-council", DATE, null,
                ParticipationStatus.CONFIRMED, false, null, null, ArbitrationSubject.report(ID), null, null);
        Activity open = new Activity(ActivityType.BRIEFING, ID, "Invented Mission", "delphi-council", DATE, null,
                ParticipationStatus.CONFIRMED, false, null, null, null, null, null);

        ActivityView allowed = mapper.activity(frame, rated, true);
        assertThat(allowed.successLabel()).isEqualTo(t.label("success", "failed"));
        assertThat(allowed.successText()).isEqualTo("SYN rating");
        assertThat(allowed.arbitrationUrl()).isEqualTo("/ctx/arbitrations/new?type=DEBRIEF&id=" + debrief);
        assertThat(mapper.activity(frame, report, true).arbitrationUrl())
                .isEqualTo("/ctx/arbitrations/new?type=REPORT&id=" + ID);
        assertThat(mapper.activity(frame, rated, false).arbitrationUrl()).isNull();
        assertThat(mapper.activity(frame, rated).arbitrationUrl()).isNull();
        assertThat(mapper.activity(frame, open, true).arbitrationUrl()).isNull();
    }

    @Test
    void theBriefingTileShowsTheCommanderOnlyIfThereIsOne() {
        BriefingTileView with = mapper.briefing(frame, briefing(COMMANDER, "cmd user", false), "Invented Mission");
        assertThat(with.url()).isEqualTo("/ctx/briefings/" + ID);
        assertThat(with.name()).isEqualTo("Invented Mission");
        assertThat(with.date()).isEqualTo(t.date(DATE));
        assertThat(with.location()).isEqualTo("Invented Place");
        assertThat(with.commander()).isEqualTo("cmd user");
        assertThat(with.commanderUrl()).isEqualTo("/ctx/user-profile/" + COMMANDER + "?tab=briefings");
        assertThat(with.factionLabel()).isEqualTo(t.label("faction", "delphi-council"));
        assertThat(with.deleted()).isFalse();
        assertThat(with.openPlaces()).isEqualTo(Briefing.DEFAULT_MAX_OPERATIVES);

        // A commander whose profile name is unknown shows a dash (ADR-056).
        BriefingTileView unnamed = mapper.briefing(frame, briefing(COMMANDER, null, true), "Invented Mission");
        assertThat(unnamed.commander()).isEqualTo(t.text("operative.none"));
        assertThat(unnamed.commanderUrl()).isEqualTo("/ctx/user-profile/" + COMMANDER + "?tab=briefings");
        assertThat(unnamed.deleted()).isTrue();

        BriefingTileView none = mapper.briefing(frame, briefing(null, null, false), null);
        assertThat(none.commander()).isNull();
        assertThat(none.commanderUrl()).isNull();
        assertThat(none.name()).isEqualTo(t.text("briefing.mission.unknown"));
    }

    @Test
    void theStatusHasALabelAndABadge() {
        assertThat(mapper.statusLabel(ParticipationStatus.TENTATIVE)).isEqualTo(t.text("participation.tentative"));
        assertThat(mapper.statusLabel(ParticipationStatus.CONFIRMED)).isEqualTo(t.text("participation.confirmed"));
        assertThat(mapper.statusLabel(ParticipationStatus.DECLINED)).isEqualTo(t.text("participation.declined"));
        assertThat(TileViewMapper.statusCss(ParticipationStatus.TENTATIVE)).isEqualTo("badge text-bg-warning");
        assertThat(TileViewMapper.statusCss(ParticipationStatus.CONFIRMED)).isEqualTo("badge text-bg-success");
        assertThat(TileViewMapper.statusCss(ParticipationStatus.DECLINED)).isEqualTo("badge text-bg-danger");
    }
    @Test
    void aBriefingTileCarriesTheImageItGets() {
        var mapper = new TileViewMapper(TestLocalizer.create());
        var frame = new de.paladinsinn.torg.dcis.web.model.Frame(TestLocalizer.create(), "/ctx", "delphi-council",
                new de.paladinsinn.torg.dcis.web.model.Brand("DCIS", null), java.util.List.of(), java.util.List.of(),
                false, false, null, null, "/ctx/", java.util.List.of());
        var briefing = org.mockito.Mockito.mock(de.paladinsinn.torg.dcis.domain.model.Briefing.class);
        org.mockito.Mockito.when(briefing.getFaction()).thenReturn("delphi-council");
        org.mockito.Mockito.when(briefing.getDate()).thenReturn(DATE);

        assertThat(mapper.briefing(frame, briefing, "SYN", "/images/mission").image().src())
                .isEqualTo("/ctx/images/mission");
        assertThat(mapper.briefing(frame, briefing, "SYN", null).image()).isNull();
    }

}
