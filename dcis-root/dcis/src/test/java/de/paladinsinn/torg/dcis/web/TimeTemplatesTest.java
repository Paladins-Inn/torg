/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.RelatedTileView;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The templates of the time inputs (ADR-044): the layout loads the time zone script of {@code torg-i18n}; the briefing
 * form has date, hour, minute, and zone; the mission form has a date field and the period picker without JavaScript
 * dependencies; the profile form has the zone select; the briefing detail shows the time of the commander.
 */
class TimeTemplatesTest {
    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    private static final UUID ID = UUID.fromString("a3f10000-0000-4000-8000-0000000000a1");

    private final TemplateEngine engine = TemplateEngine.createPrecompiled(ContentType.Html);
    private final MessageLocalizer t = TestLocalizer.create();
    private final UserTime time = new UserTime(r -> BERLIN, new TorgI18nProperties(),
            Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC)).withZone(BERLIN, Locale.UK);
    private final HistoryQuery history = mock(HistoryQuery.class);
    private BriefingViewMapper mapper;
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        when(history.defaultText(any(), any())).thenReturn("entry");
        CatalogReferencePort catalog = mock(CatalogReferencePort.class);
        when(catalog.factions()).thenReturn(List.of("delphi-council"));
        mapper = new BriefingViewMapper(t, new Factions(catalog, "delphi-council"), history, new FormDates(time),
                new TileViewMapper(t), mock(TileImageQuery.class));
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "syn-user", null, "/ctx/briefings", List.of());
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    private String render(final String template, final Map<String, Object> params) {
        StringOutput output = new StringOutput();
        engine.render(template, params, output);
        return output.toString();
    }

    private Map<String, Object> view(final Object view) {
        Map<String, Object> params = new HashMap<>();
        params.put("view", view);
        params.put("related", new RelatedTileView(t, null, null));
        return params;
    }

    @Test
    void theBriefingFormHasDateHourMinuteAndZoneAndTheLayoutLoadsTheZoneScript() {
        String html = render("dcis/pages/briefingForm.jte", view(mapper.briefingForm(frame, null, null, List.of(),
                null, List.of())));

        assertThat(html).contains("src=\"/ctx/torg/js/time-zone.js\" defer")
                .contains("id=\"f-date\" name=\"date\" type=\"date\"")
                .contains("id=\"f-hour\" name=\"hour\"").contains("<option value=\"23\"")
                .contains("id=\"f-minute\" name=\"minute\"").contains("<option value=\"55\"")
                .contains("id=\"f-time-zone\" name=\"timeZone\"")
                .contains("<option value=\"Europe/Berlin\" selected")
                .contains("hx-include=\"#f-mission, #f-hour, #f-minute, #f-time-zone\"")
                .doesNotContain("datetime-local");
    }

    @Test
    void theEditFormOfABriefingHasNoMissionTrigger() {
        Briefing briefing = Briefing.builder().id(ID).version(1).mission(ID).faction("delphi-council")
                .date(OffsetDateTime.parse("2027-01-10T18:00:00Z")).timeZone("Asia/Tokyo").location("Table").build();

        String html = render("dcis/pages/briefingForm.jte", view(mapper.briefingForm(frame, briefing, null,
                List.of(), "Mission", List.of())));

        assertThat(html).contains("value=\"2027-01-11\"").contains("<option value=\"03\" selected")
                .contains("<option value=\"Asia/Tokyo\" selected").doesNotContain("mission-options");
    }

    @Test
    void theMissionFormHasADateFieldAndThePeriodPicker() {
        Mission mission = Mission.builder().id(ID).version(1).name("Mission").faction("delphi-council")
                .start(OffsetDateTime.parse("2026-12-31T23:00:00Z")).period(Period.ofDays(14)).build();

        String html = render("dcis/pages/missionForm.jte", Map.of("view", mapper.missionForm(frame, mission, false,
                null, new OperativeCaller("orga", Set.of("ORGA")), List.of())));

        assertThat(html).contains("id=\"f-start\" name=\"start\" type=\"date\" value=\"2027-01-01\"")
                .contains("data-period-picker").contains("<legend")
                .contains("name=\"periodMonths\" type=\"number\" min=\"0\"").contains("value=\"0\"")
                .contains("name=\"periodWeeks\"").contains("value=\"2\"")
                .contains("name=\"periodDays\"")
                .contains("hidden data-period-quick").contains(">1 week</button>").contains(">3 months</button>")
                .contains("The mission ends on 15 Jan 2027 at 00:00.")
                .contains("data-template=\"The mission ends on {0} at 00:00.\"")
                .contains("src=\"/ctx/js/period-picker.js\" defer")
                .doesNotContain("aria-live=\"polite\" data-period-end").doesNotContain("datetime-local");
    }

    @Test
    void theBriefingDetailShowsThePersonalRatingBelowTheTileOfTheTeamMember() {
        UUID operative = UUID.fromString("a3f10000-0000-4000-8000-0000000000a2");
        Briefing briefing = Briefing.builder().id(ID).version(1).mission(ID).faction("delphi-council")
                .date(OffsetDateTime.parse("2027-01-10T18:00:00Z")).location("Table")
                .participant(OperativeParticipant.builder().operative(operative)
                        .status(ParticipationStatus.CONFIRMED).build()).build();
        ParticipantTile tile = new ParticipantTile(operative, "SYN Operative", "delphi-council", "core-earth", "Tester",
                null, ClearanceLevel.ALPHA, ParticipationStatus.CONFIRMED, false, false);
        Debrief debrief = Debrief.builder().id(ID).briefing(ID).success(OutcomeLevel.SUCCESS)
                .operativeDebrief(OperativeDebrief.builder().operative(operative).success(OutcomeLevel.GOOD)
                        .description("SYN rating <i>x</i>").build()).build();

        String html = render("dcis/pages/briefingDetail.jte", view(mapper.briefingDetail(frame, briefing, "Mission",
                List.of(tile), List.of(), Set.of(), List.of(), Optional.of(debrief), new OperativeCaller("syn-user",
                        Set.of("HANDLER")), List.of())));

        assertThat(html).contains("dcis-team-rating", t.text("activity.success", t.label("success", "good")),
                "SYN rating &lt;i&gt;x&lt;/i&gt;").doesNotContain("<i>x</i>");
    }

    @Test
    void theBriefingDetailShowsTheTimeOfTheCommander() {
        Briefing briefing = Briefing.builder().id(ID).version(1).mission(ID).faction("delphi-council")
                .date(OffsetDateTime.parse("2027-01-10T18:00:00Z")).timeZone("Asia/Tokyo").location("Table").build();

        String html = render("dcis/pages/briefingDetail.jte", view(mapper.briefingDetail(frame, briefing, "Mission",
                List.of(), List.of(), Set.of(), List.of(), Optional.empty(), new OperativeCaller("syn-user",
                        Set.of("HANDLER")), List.of())));

        assertThat(html).contains("11 Jan 2027, 03:00").contains("(Asia/Tokyo)");
    }
}
