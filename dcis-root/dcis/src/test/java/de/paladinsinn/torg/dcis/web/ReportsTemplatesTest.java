/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.ProfileName;
import de.paladinsinn.torg.dcis.application.port.in.RegistrationView;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.web.model.RelatedTileView;
import de.paladinsinn.torg.dcis.web.model.MissionTileView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.mockito.Mockito.mock;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.COMMANDER;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.COMMANDER_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.FOREIGN_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.HANDLER;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.HOME;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.NOTE_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.NOW;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.ORGA;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.OWN_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.REPORT_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.member;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.note;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.operative;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.report;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.tile;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the precompiled templates of the report and note pages with synthetic view models: escaping of user text,
 * the actions by role, and the pages without CSRF token.
 */
class ReportsTemplatesTest {
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(), ZoneOffset.UTC);

    private final TemplateEngine engine = TemplateEngine.createPrecompiled(ContentType.Html);
    private final MessageLocalizer t = ReportsWebFixtures.localizer();
    private ReportViewMapper reports;
    private NoteViewMapper notes;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        notes = new NoteViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.properties(),
                ReportsWebFixtures.history());
        reports = new ReportViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.properties(),
                ReportsWebFixtures.history(), notes, new TileViewMapper(t), mock(TileImageQuery.class));
    }

    private String render(final String template, final Object view) {
        StringOutput output = new StringOutput();
        engine.render(template, Map.<String, Object>of("view", view), output);
        return output.toString();
    }

    private Frame frame(final boolean csrf) {
        return ReportsWebFixtures.frame(t, csrf);
    }

    private Report team() {
        return report(member(OWN_ID, ParticipationStatus.TENTATIVE),
                member(FOREIGN_ID, ParticipationStatus.CONFIRMED).withDebrief("Held <b>the</b> line.",
                        OutcomeLevel.GOOD));
    }

    private List<ParticipantTile> tiles() {
        return List.of(tile(OWN_ID, ParticipationStatus.TENTATIVE, true),
                tile(FOREIGN_ID, ParticipationStatus.CONFIRMED, false));
    }

    @Test
    void theDetailPageOfTheCommanderOffersEveryTeamAction() {
        String html = render("dcis/pages/reportDetail.jte", reports.detail(frame(true), team(), tiles(),
                Optional.of(note()), List.of(operative(UUID_OTHER, "Free <i>one</i>", false)), COMMANDER, "team",
                List.of("Oops <b>")));

        assertThat(html).contains("Raid &lt;i&gt;on&lt;/i&gt; docks").doesNotContain("Raid <i>on</i>")
                .contains("/reports/" + REPORT_ID + "/edit")
                .contains("name=\"_csrf\" value=\"token-1\"")
                .contains("/team/" + OWN_ID + "/confirm").contains("name=\"factionMismatchAcknowledged\"")
                .contains("/team/" + OWN_ID + "/decline").contains("/team/" + OWN_ID + "/unregister")
                .contains("/team/" + FOREIGN_ID + "/debrief")
                .contains("Held &lt;b&gt;the&lt;/b&gt; line.").doesNotContain("Held <b>the</b> line.")
                .contains("Oops &lt;b&gt;").contains("Free &lt;i&gt;one&lt;/i&gt;")
                .contains("Rumour &lt;b&gt;").contains("dcis-participant-tile")
                .contains("href=\"/ctx/user-profile/" + COMMANDER_ID + "?tab=briefings\"");
    }

    /** The confirmation of a declined registration sends back that the page showed it as declined (ADR-056). */
    @Test
    void theConfirmationOfADeclinedRegistrationSaysSo() {
        String declined = render("dcis/pages/reportDetail.jte", reports.detail(frame(true),
                report(member(OWN_ID, ParticipationStatus.DECLINED)),
                List.of(tile(OWN_ID, ParticipationStatus.DECLINED, false)), Optional.empty(), List.of(), COMMANDER,
                "team", List.of()));

        assertThat(declined).contains("/confirm").contains("name=\"shownDeclined\" value=\"true\"");
        assertThat(render("dcis/pages/reportDetail.jte", reports.detail(frame(true), team(), tiles(),
                Optional.empty(), List.of(), COMMANDER, "team", List.of()))).contains("/confirm")
                .doesNotContain("shownDeclined");
    }

    @Test
    void theDetailPageOfAHandlerOffersNoCommanderActionsAndWorksWithoutCsrf() {
        Report confirmed = report(member(OWN_ID, ParticipationStatus.CONFIRMED).withDebrief("Done.",
                OutcomeLevel.SUCCESS));
        String html = render("dcis/pages/reportDetail.jte", reports.detail(frame(false), confirmed,
                List.of(tile(OWN_ID, ParticipationStatus.CONFIRMED, false)), Optional.empty(),
                List.of(operative(OWN_ID, "Own", false)), HANDLER, "details", List.of()));

        assertThat(html).doesNotContain("_csrf\" value").doesNotContain("/edit\"").doesNotContain("/confirm")
                .contains("/team/" + OWN_ID + "/unregister").contains("Done.");
    }

    @Test
    void aDeletedReportOffersRestoreInsteadOfEditAndAMaskedCommanderIsNamedAsHidden() {
        Report deleted = report().delete(CLOCK).toBuilder().commander(null).build();
        String html = render("dcis/pages/reportDetail.jte", reports.detail(frame(true), deleted, List.of(),
                Optional.empty(), List.of(), ORGA, "details", List.of()));
        String withoutCsrf = render("dcis/pages/reportDetail.jte", reports.detail(frame(false), deleted, List.of(),
                Optional.empty(), List.of(), ORGA, "details", List.of()));

        assertThat(html).contains("/reports/" + REPORT_ID + "/restore").doesNotContain("dcis-delete-modal")
                .contains("Not shown");
        assertThat(withoutCsrf).contains("/restore");
    }

    @Test
    void theFormsShowTheStateOfTheEntryAndEscapeTheValues() {
        String create = render("dcis/pages/reportForm.jte", reports.form(frame(true), null, null,
                List.of(note()), COMMANDER, "Cora Commander", List.of()));
        String edit = render("dcis/pages/reportForm.jte", reports.form(frame(false), team(), null,
                List.of(note()), ORGA, null, List.of("Bad <input>")));

        assertThat(create).contains("name=\"shownFor\" value=\"" + HOME + "\"").contains("type=\"date\"")
                .doesNotContain("name=\"version\"").contains("Rumour &lt;b&gt;");
        assertThat(edit).doesNotContain("name=\"version\"").contains("Bad &lt;input&gt;")
                .contains("dcis-history-modal").doesNotContain("<i>on</i>");
    }

    @Test
    void theListsShowTilesPagingAndTheRestoreOfDeletedReports() {
        Report deleted = report().delete(CLOCK);
        var filter = new ReportFilter(COMMANDER_ID, NOW, NOW, true);
        // The commander filter is a select of user profiles; the names are escaped (ADR-056).
        List<Option> commanders = List.of(new Option("", "All commanders", false),
                new Option(COMMANDER_ID.toString(), "Boss <b>", true));
        String manager = render("dcis/pages/reportList.jte", reports.list(frame(true), filter, commanders, ORGA,
                new Page<>(List.of(report(), deleted), 1, 12, 30)));
        String plain = render("dcis/pages/reportList.jte", reports.list(frame(false), ReportFilter.all(), List.of(),
                HANDLER, new Page<>(List.of(), 0, 12, 0)));
        String fragment = render("dcis/fragments/reportResults.jte", reports.list(frame(false), ReportFilter.all(),
                List.of(), ORGA, new Page<>(List.of(deleted), 0, 12, 1)));

        assertThat(manager).contains("dcis-activity-report").contains("/restore").contains("name=\"commander\"")
                .contains("<select").contains("<option value=\"\">All commanders</option>")
                .contains("value=\"" + COMMANDER_ID + "\" selected").contains("Boss &lt;b&gt;")
                .contains("name=\"includeDeleted\"").contains("hx-get=").contains("Hand in a report");
        assertThat(plain).contains("No reports found.").doesNotContain("name=\"commander\"")
                .doesNotContain("Hand in a report");
        assertThat(fragment).contains("/restore").doesNotContain("name=\"_csrf\"");
    }

    @Test
    void theRegistrationPageOffersTheOwnOperatives() {
        var found = new RegistrationView(ActivityType.REPORT, REPORT_ID, "Raid <b>", HOME, NOW, null,
                new ProfileName(COMMANDER_ID, "commander"), null);
        var open = List.of(operative(OWN_ID, "Own <i>", false));
        String withCommander = render("dcis/pages/reportRegistration.jte", reports.registration(frame(true), found,
                open, Set.of(OWN_ID), Set.of(), List.of("Oops")));
        String bare = render("dcis/pages/reportRegistration.jte", reports.registration(frame(false),
                new RegistrationView(ActivityType.REPORT, REPORT_ID, "Raid", HOME, NOW, null, null, null),
                List.of(operative(FOREIGN_ID, "Taken", false)), Set.of(), Set.of(), List.of()));

        assertThat(withCommander).contains("Raid &lt;b&gt;").contains("Own &lt;i&gt;").contains("Oops")
                .contains("href=\"/ctx/user-profile/" + COMMANDER_ID + "?tab=briefings\"").contains("name=\"operative\"");
        assertThat(bare).contains("/team/" + FOREIGN_ID + "/unregister").doesNotContain("name=\"operative\"")
                .doesNotContain("/user-profile/" + COMMANDER_ID);
        assertThat(withCommander).doesNotContain("dcis-awaiting-consent");
    }

    @Test
    void theRegistrationPageOffersTheConsentOfTheOwner() {
        var found = new RegistrationView(ActivityType.REPORT, REPORT_ID, "Raid", HOME, NOW, null, null, null);
        var foreign = operative(FOREIGN_ID, "Foreign", false).toBuilder().faction("tpi").build();
        String withCsrf = render("dcis/pages/reportRegistration.jte", reports.registration(frame(true), found,
                List.of(operative(OWN_ID, "Own", false), foreign), Set.of(), Set.of(OWN_ID, FOREIGN_ID), List.of()));
        String withoutCsrf = render("dcis/pages/reportRegistration.jte", reports.registration(frame(false), found,
                List.of(operative(OWN_ID, "Own", false)), Set.of(), Set.of(OWN_ID), List.of()));

        assertThat(withCsrf).contains("dcis-awaiting-consent").contains("/team/" + OWN_ID + "/confirm")
                .contains("/team/" + OWN_ID + "/decline").contains("/team/" + FOREIGN_ID + "/confirm")
                .contains("id=\"ack-" + FOREIGN_ID + "\"").doesNotContain("id=\"ack-" + OWN_ID + "\"")
                .contains("name=\"_csrf\"");
        assertThat(withoutCsrf).contains("/team/" + OWN_ID + "/confirm");
    }

    @Test
    void theNotePagesEscapeTheTextAndHideTheInternalNoteFromHandlers() {
        NoteToOperatives onlyHome = note().toBuilder().clearFactions().faction(HOME).build();
        String orga = render("dcis/pages/noteDetail.jte", notes.detail(frame(true), onlyHome, ORGA,
                List.of("Oops <b>")));
        String handler = render("dcis/pages/noteDetail.jte", notes.detail(frame(false), note(), HANDLER,
                List.of()));
        String deleted = render("dcis/pages/noteDetail.jte", notes.detail(frame(true), note().delete(CLOCK), ORGA,
                List.of()));
        String deletedWithoutCsrf = render("dcis/pages/noteDetail.jte", notes.detail(frame(false),
                note().delete(CLOCK), ORGA, List.of()));

        assertThat(orga).contains("Rumour &lt;b&gt;").contains("Secret plan").contains("Oops &lt;b&gt;")
                .contains("id=\"assign-tpi\"").contains("dcis-delete-modal");
        assertThat(handler).doesNotContain("Secret plan").doesNotContain("/edit").doesNotContain("/notes-to-operatives/" + NOTE_ID + "/factions");
        assertThat(deleted).contains("/restore").doesNotContain("dcis-delete-modal");
        assertThat(deletedWithoutCsrf).contains("/restore");
    }

    @Test
    void theNoteFormAndListsAndTheReportsTabRender() {
        String create = render("dcis/pages/noteForm.jte", notes.form(frame(true), null, null,
                note().toBuilder().version(null).build(), List.of("Bad <input>")));
        String edit = render("dcis/pages/noteForm.jte", notes.form(frame(false), note(), null, null, List.of()));
        String list = render("dcis/pages/noteList.jte", notes.list(frame(true), new NoteToOperativesFilter("q", true),
                ORGA, new Page<>(List.of(note(), note().delete(CLOCK)), 1, 12, 30)));
        String plain = render("dcis/pages/noteList.jte", notes.list(frame(false), NoteToOperativesFilter.all(),
                HANDLER, new Page<>(List.of(), 0, 12, 0)));
        String tab = render("dcis/fragments/noteReports.jte", reports.noteReports(frame(false), "/ctx/x/reports", false,
                HANDLER, new Page<>(List.of(report()), 1, 12, 30)));
        String emptyTab = render("dcis/fragments/noteReports.jte", reports.noteReports(frame(false), "/ctx/x/reports", false,
                HANDLER, new Page<>(List.of(), 0, 12, 0)));

        assertThat(create).contains("Bad &lt;input&gt;").doesNotContain("name=\"version\"")
                .contains("name=\"factions\"");
        assertThat(edit).doesNotContain("name=\"version\"").contains("name=\"shownPublishDate\"", "name=\"shownFactions\"").contains("dcis-history-modal");
        assertThat(list).contains("dcis-note-tile").contains("Create a note").contains("name=\"includeDeleted\"");
        assertThat(plain).contains("No notes to operatives found.").doesNotContain("Create a note");
        assertThat(tab).contains("dcis-activity-report").contains("hx-get=\"/ctx/x/reports?page=1\"")
                .contains("hx-get=\"/ctx/x/reports?page=3\"");
        assertThat(emptyTab).contains("No reports answer this note yet").doesNotContain("note-reports-deleted");
        String managerTab = render("dcis/fragments/noteReports.jte", reports.noteReports(frame(true), "/ctx/x/reports",
                true, ORGA, new Page<>(List.of(report().delete(CLOCK)), 0, 12, 1)));
        String managerTabWithoutCsrf = render("dcis/fragments/noteReports.jte", reports.noteReports(frame(false),
                "/ctx/x/reports", true, ORGA, new Page<>(List.of(report().delete(CLOCK)), 0, 12, 1)));
        assertThat(managerTab).contains("note-reports-deleted").contains("/restore").contains("name=\"_csrf\"");
        assertThat(managerTabWithoutCsrf).contains("/restore").doesNotContain("name=\"_csrf\"");
    }

    private static final java.util.UUID UUID_OTHER = java.util.UUID.fromString("66666666-6666-4666-8666-666666666666");

    @Test
    void theReportFormShowsTheNoteTileAndReloadsItAfterTheDateReloadedTheNotes() {
        StringOutput output = new StringOutput();
        engine.render("dcis/pages/reportForm.jte", Map.<String, Object>of(
                "view", reports.form(frame(true), null, null, List.of(note()), COMMANDER, "Cora Commander", List.of()),
                RelatedTileView.ATTRIBUTE, new RelatedTileView(t, null, notes.tile(frame(true), note()))), output);
        String html = output.toString();

        // the date reloads the notes, the select and the reload of the options reload the tile beside the fields
        assertThat(html).contains("hx-get=\"/ctx/reports/note-options")
                .contains("hx-get=\"/ctx/reports/note-tile\"")
                .contains("hx-trigger=\"change, htmx:after:settle\"")
                .contains("id=\"dcis-related-tile\"")
                .contains("dcis-note-tile")
                .contains("enctype=\"multipart/form-data\"")
                .contains("name=\"imageFile\"")
                // the faction of a new report is the selected one, shown as text
                .doesNotContain("name=\"factionSlug\"");
        assertThat(render("dcis/pages/reportForm.jte", reports.form(frame(true), null, null, List.of(),
                COMMANDER, "Cora Commander", List.of()))).doesNotContain("dcis-note-tile");
    }

    @Test
    void theRelatedTileFragmentShowsTheMissionTheNoteOrNothing() {
        MissionTileView mission = new MissionTileView("/ctx/missions/m", "SYN Mission", frame(true).image("/images/x"), "start",
                true, "Delphi Council", false, null);

        assertThat(renderRelated(new RelatedTileView(t, mission, null))).contains("dcis-mission-tile")
                .contains("href=\"/ctx/missions/m\"").contains("src=\"/ctx/images/x\"");
        assertThat(renderRelated(new RelatedTileView(t, null, notes.tile(frame(true), note())))).contains("dcis-note-tile");
        assertThat(renderRelated(new RelatedTileView(t, null, null)).isBlank()).isTrue();
    }

    private String renderRelated(final RelatedTileView related) {
        StringOutput output = new StringOutput();
        engine.render("dcis/fragments/relatedTile.jte", Map.<String, Object>of(RelatedTileView.ATTRIBUTE, related),
                output);
        return output.toString();
    }
}
