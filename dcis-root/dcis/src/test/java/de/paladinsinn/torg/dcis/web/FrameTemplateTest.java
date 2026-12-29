/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.image.web.FramedImages;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.ActivityListView;
import de.paladinsinn.torg.dcis.web.model.ActivityView;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.BriefingTileView;
import de.paladinsinn.torg.dcis.web.model.DebriefListView;
import de.paladinsinn.torg.dcis.web.model.ErrorView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.HomeBriefingsView;
import de.paladinsinn.torg.dcis.web.model.MissionBriefingsView;
import de.paladinsinn.torg.dcis.web.model.Notice;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.Paging;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The frame of every page (ADR-020, ADR-024, ADR-044, concept {@code accessability.adoc}): the sidebar with the faction
 * selection above the user block, the own profile as button with the name, one link to the user profiles, the
 * language bar of flags; the one global live region; the toasts without live role of their own; the templates of the
 * notifications that an HTMX request shows in place; and the tiles of deleted entries that the viewer may not open.
 */
class FrameTemplateTest {
    private static final List<Option> LANGUAGES = List.of(new Option("en", "English", true),
            new Option("de", "Deutsch", false));
    private static final List<Option> FACTIONS = List.of(new Option("invented-order", "Invented Order", true));

    private final TemplateEngine engine = TemplateEngine.createPrecompiled(ContentType.Html);
    private final MessageLocalizer t = TestLocalizer.create();

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    private Frame frame(final boolean signedIn, final Notice notice, final boolean manager) {
        return new Frame(t, "/ctx", "invented-order", new Brand("DCIS", null), FACTIONS, LANGUAGES, signedIn, false,
                signedIn ? "syn-handler" : null, null, "/ctx/operative",
                List.of(new Option("q", "a b", false)), notice, manager);
    }

    private String page(final Frame frame) {
        return render("dcis/pages/error.jte", Map.of("view", new ErrorView(frame, "error.forbidden.title",
                "error.forbidden.text", "/ctx/")));
    }

    private String render(final String template, final Map<String, Object> params) {
        StringOutput output = new StringOutput();
        engine.render(template, params, output);
        return output.toString();
    }

    private static String sidebar(final String html) {
        int start = html.indexOf("<aside");
        return html.substring(start, html.indexOf("</aside>", start));
    }

    private Frame frameWithStatus(final String statusUrl) {
        return new Frame(t, "/ctx", "invented-order", new Brand("DCIS", null), FACTIONS, LANGUAGES, false, false, null,
                null, "/ctx/operative", List.of(), null, false, null, false, new FramedImages(Frame.NO_FRAMINGS),
                statusUrl);
    }

    private String footer(final Frame frame) {
        return render("dcis/layout/footer.jte", Map.of("frame", frame));
    }

    @Test
    void theFooterLinksTheConfiguredStatusPageInANewTabAndSaysSo() {
        String footer = footer(frameWithStatus(" https://status.example.test/synthetic "));

        assertThat(footer).contains("<a class=\"text-reset text-nowrap\" href=\"https://status.example.test/synthetic\""
                        + " target=\"_blank\" rel=\"noopener noreferrer\">")
                .contains("System Status<span class=\"visually-hidden\"> (opens in a new tab)</span></a>");
    }

    /** Every application has the same order (ADR-054). */
    @Test
    void theLinksOfTheFooterHaveTheSharedOrder() {
        assertThat(footer(frameWithStatus("https://status.example.test/synthetic"))).containsSubsequence(
                "/articles/imprint", "/articles/terms-of-service", "/articles/data-protection", "ookie",
                "/articles/about", "/articles/changelog", "https://status.example.test/synthetic");
    }

    @Test
    void theFooterShowsNoStatusLinkWithoutAnAddress() {
        for (String blank : new String[] {null, "", "   "}) {
            assertThat(footer(frameWithStatus(blank))).as("[" + blank + "]")
                    .doesNotContain("System Status", "_blank").contains("/ctx/articles/terms-of-service");
        }
    }

    @Test
    void theNoteAboutTheNewTabIsTranslatedWithItsDiacritics() {
        Map<Locale, String> notes = Map.of(Locale.GERMAN, "(öffnet in einem neuen Tab)",
                Locale.FRENCH, "(s'ouvre dans un nouvel onglet)", Locale.forLanguageTag("es"),
                "(se abre en una pestaña nueva)");

        notes.forEach((locale, note) -> {
            LocaleContextHolder.setLocale(locale);
            assertThat(footer(frameWithStatus("https://status.example.test/synthetic"))).as(locale.toString())
                    .contains("<span class=\"visually-hidden\"> " + note + "</span>");
        });
    }

    @Test
    void theFactionSelectionStandsAboveTheUserBlockAndTheLanguageBarBelowIt() {
        String sidebar = sidebar(page(frame(true, null, false)));

        int faction = sidebar.indexOf("id=\"dcis-faction\"");
        int user = sidebar.indexOf("dcis-user-block");
        int language = sidebar.indexOf("dcis-language-bar");
        assertThat(faction).isPositive().isLessThan(user);
        assertThat(user).isLessThan(language);
        assertThat(sidebar.indexOf("/logout")).isGreaterThan(user).isLessThan(language);
    }

    @Test
    void theFactionFormHasAVisibleSwitchButtonAndNoAutomaticSubmission() {
        String sidebar = sidebar(page(frame(false, null, false)));
        String form = sidebar.substring(sidebar.indexOf("id=\"dcis-faction\""), sidebar.indexOf("dcis-user-block"));

        assertThat(form).contains("<button type=\"submit\" class=\"btn btn-sm btn-outline-light flex-shrink-0\""
                + " id=\"dcis-faction-switch\"><i class=\"bi bi-arrow-left-right me-1\" aria-hidden=\"true\"></i>"
                + "Switch</button>");
        assertThat(sidebar).doesNotContain("data-autosubmit", "<noscript>");
    }

    @Test
    void theOwnProfileIsTheButtonWithTheNameAndTheUserProfilesAreOneLink() {
        String sidebar = sidebar(page(frame(true, null, false)));

        assertThat(sidebar).contains("<a class=\"btn btn-sm btn-outline-light torg-profile-button\""
                        + " id=\"dcis-own-profile\" href=\"/ctx/user-profile/me\">"
                        + "<i class=\"bi bi-person-circle me-1\" aria-hidden=\"true\"></i>"
                        + "<span class=\"torg-profile-name\">syn-handler</span>"
                        + "<span class=\"visually-hidden\">(open my profile)</span></a>")
                .contains("href=\"/ctx/user-profile\"><i class=\"bi bi-person-vcard me-2\" aria-hidden=\"true\"></i>"
                        + "User Profiles</a>")
                .doesNotContain("List User Profiles").doesNotContain("<ul class=\"nav flex-column ms-3\">");
    }

    @Test
    void anAnonymousVisitorGetsTheLoginAndNoProfileLink() {
        String sidebar = sidebar(page(frame(false, null, false)));

        assertThat(sidebar).contains("href=\"/ctx/oauth2/authorization/sso?returnTo=%2Foperative%3Fq%3Da%2Bb\"")
                .contains("href=\"/ctx/user-profile\"")
                .doesNotContain("/user-profile/me").doesNotContain("data-notification-bell");
        assertThat(sidebar.indexOf("id=\"dcis-faction\"")).isLessThan(sidebar.indexOf("oauth2/authorization/sso"));
    }

    @Test
    void theLanguageBarIsAListOfFlagLinksThatMarksTheCurrentLanguage() {
        String sidebar = sidebar(page(frame(false, null, false)));

        assertThat(sidebar).contains("<nav class=\"dcis-language-bar\" aria-label=\"Language\">")
                .contains("<a class=\"dcis-language-flag active\" href=\"/ctx/operative?q=a+b&amp;lang=en\"")
                .contains("lang=\"en\" hreflang=\"en\" title=\"English\"")
                .contains("aria-current=\"true\"")
                .contains("<img src=\"/ctx/torg/flags/gb.svg\" alt=\"English\" width=\"32\" height=\"24\"")
                .contains("<a class=\"dcis-language-flag\" href=\"/ctx/operative?q=a+b&amp;lang=de\"")
                .contains("lang=\"de\" hreflang=\"de\" title=\"Deutsch\"")
                .contains("<img src=\"/ctx/torg/flags/de.svg\" alt=\"Deutsch\"")
                .doesNotContain("id=\"dcis-language\"").doesNotContain("name=\"lang\"");
        assertThat(sidebar.split("aria-current=\"true\"", -1)).hasSize(2);
    }

    @Test
    void aLanguageWithoutFlagShowsItsName() {
        Frame frame = new Frame(t, "/ctx", "invented-order", new Brand("DCIS", null), FACTIONS,
                List.of(new Option("x-invented", "Invented", true)), false, false, null, null, "/ctx/", List.of());

        assertThat(sidebar(page(frame))).contains("title=\"Invented\"").doesNotContain("torg/flags");
    }

    @Test
    void everyPageHasOneEmptyLiveRegion() {
        String html = page(frame(true, Notice.NOT_FOUND, false));

        assertThat(html).contains("<div id=\"dcis-live\" class=\"visually-hidden\" role=\"status\" aria-live=\"polite\""
                + " aria-atomic=\"true\"></div>");
        assertThat(html.split("aria-live=", -1)).hasSize(2);
    }

    @Test
    void aToastHasNoLiveRoleOfItsOwnAndInfoUsesTheBrandColourClass() {
        String html = page(frame(false, Notice.LOGIN_REQUIRED, false));
        String toast = html.substring(html.indexOf("id=\"dcis-toast-container\""), html.indexOf("<main"));

        assertThat(toast).contains("class=\"toast show torg-toast torg-toast-info border-0 mb-2\"")
                .contains("data-torg-toast-code=\"login-required\"").contains("class=\"torg-toast-text\"")
                .doesNotContain("role=").doesNotContain("aria-live").doesNotContain("aria-atomic");
    }

    @Test
    void theLayoutCarriesTheTemplatesOfTheNotificationsShownInPlace() {
        String html = page(frame(false, null, false));
        String templates = html.substring(html.indexOf("</main>"));

        assertThat(templates).contains("<template data-dcis-toast-template=\"not-found\">")
                .contains("class=\"toast torg-toast torg-toast-info border-0 mb-2\"")
                .contains("The page you asked for does not exist.")
                .contains("<template data-dcis-mark-template=\"not-found\">Not available: it does not exist, or you"
                        + " may not see it.</template>")
                .doesNotContain("data-torg-toast-code=").doesNotContain("data-dcis-toast-template=\"login-required\"")
                .doesNotContain("oauth2/authorization/sso\"><i class=\"bi bi-key-fill me-1\" aria-hidden=\"true\">"
                        + "</i>Log in</a>\n            </div>\n    </div>\n</div></template>");
    }

    @Test
    void theTileOfALockedBriefingSendsAnHtmxRequestInsteadOfLoadingThePage() {
        BriefingTileView tile = new BriefingTileView("/ctx/briefings/b1", "SYN Mission", "2026-03-01", "Table", null,
                null, "Invented Order", true, null, null);

        String locked = render("dcis/fragments/briefingTile.jte", Map.of("tile", tile, "t", t, "locked", true));
        String open = render("dcis/fragments/briefingTile.jte", Map.of("tile", tile, "t", t));

        assertThat(locked).contains("href=\"/ctx/briefings/b1\" hx-get=\"/ctx/briefings/b1\" hx-swap=\"none\""
                + " hx-push-url=\"false\">SYN Mission</a>");
        assertThat(open).contains("href=\"/ctx/briefings/b1\">SYN Mission</a>").doesNotContain("hx-get");
    }

    @Test
    void theTilesOfLockedDebriefsAndReportsSendAnHtmxRequestToo() {
        DebriefListView.Row debrief = new DebriefListView.Row("/ctx/debriefs/d1", "SYN Mission", "2026-03-01", null,
                true, true, null);
        ActivityView report = new ActivityView("report", "Report", "/ctx/reports/r1", "SYN Report", "2026-03-01",
                null, null, null, null, "Invented Order", false, true, null);

        assertThat(render("dcis/fragments/debriefTile.jte", Map.of("tile", debrief, "t", t, "locked", true)))
                .contains("hx-get=\"/ctx/debriefs/d1\" hx-swap=\"none\" hx-push-url=\"false\">SYN Mission</a>");
        assertThat(render("dcis/fragments/activityTile.jte", Map.of("tile", report, "t", t, "locked", true)))
                .contains("hx-get=\"/ctx/reports/r1\" hx-swap=\"none\" hx-push-url=\"false\">SYN Report</a>");
        assertThat(render("dcis/fragments/activityTile.jte", Map.of("tile", report, "t", t)))
                .doesNotContain("hx-get");
    }

    @Test
    void theTilesOfThePersonnelFileShowTheRatingAndTheArbitrationButtonOnlyWhenSet() {
        ActivityView briefing = new ActivityView("briefing", "Briefing", "/ctx/briefings/b1", "SYN Mission",
                "2026-03-01", null, null, null, "Failed", "Invented Order", false, false, null, "SYN rating <b>x</b>",
                "/ctx/arbitrations/new?type=DEBRIEF&id=d1", null);
        ActivityView report = new ActivityView("report", "Report", "/ctx/reports/r1", "SYN Report", "2026-03-01",
                null, null, null, "Good success", "Invented Order", false, false, null, "SYN report rating",
                "/ctx/arbitrations/new?type=REPORT&id=r1", null);
        ActivityView plain = new ActivityView("briefing", "Briefing", "/ctx/briefings/b2", "SYN Plain",
                "2026-03-01", null, null, null, null, "Invented Order", false, false, null);

        String rated = render("dcis/fragments/activityTile.jte", Map.of("tile", briefing, "t", t));
        assertThat(rated).contains(t.text("activity.success", "Failed"), "SYN rating &lt;b&gt;x&lt;/b&gt;",
                "href=\"/ctx/arbitrations/new?type=DEBRIEF&amp;id=d1\"", "data-dcis-arbitration-start=\"debrief\"",
                t.text("arbitration.action.start.debrief")).doesNotContain("<b>x</b>");
        String ofReport = render("dcis/fragments/activityTile.jte", Map.of("tile", report, "t", t));
        assertThat(ofReport).contains("SYN report rating", "data-dcis-arbitration-start=\"report\"",
                t.text("arbitration.action.start.report"));
        assertThat(ofReport.split(java.util.regex.Pattern.quote(t.text("activity.success", "Good success")), -1))
                .as("the report tile shows its success once").hasSize(2);
        assertThat(render("dcis/fragments/activityTile.jte", Map.of("tile", plain, "t", t)))
                .doesNotContain("dcis-activity-rating", "data-dcis-arbitration-start", "dcis-activity-success");
    }

    @Test
    void theActivitiesLockTheDeletedEntriesForAReaderWhoIsNoManager() {
        ActivityView deleted = new ActivityView("briefing", "Briefing", "/ctx/briefings/b2", "SYN Deleted",
                "2026-03-01", null, null, null, null, "Invented Order", false, true, null);
        ActivityView active = new ActivityView("briefing", "Briefing", "/ctx/briefings/b3", "SYN Active",
                "2026-03-01", null, null, null, null, "Invented Order", false, false, null);
        Paging paging = Paging.of(1, 1, 2, number -> "/ctx/user-profile/p/briefings?page=" + number);

        String commander = render("dcis/fragments/activityResults.jte", Map.of("view", new ActivityListView(
                "/ctx/user-profile/p/briefings", "dcis-commander-briefings", t, List.of(deleted, active), true, true,
                false, null, paging, null)));
        String manager = render("dcis/fragments/activityResults.jte", Map.of("view", new ActivityListView(
                "/ctx/user-profile/p/briefings", "dcis-commander-briefings", t, List.of(deleted, active), true, true,
                true, null, paging, null)));

        assertThat(commander).contains("hx-get=\"/ctx/briefings/b2\"").doesNotContain("hx-get=\"/ctx/briefings/b3\"");
        assertThat(manager).doesNotContain("hx-get=\"/ctx/briefings/b2\"");
    }

    @Test
    void theSwappedBriefingListsAnnounceTheNumberOfTheirEntries() {
        BriefingTileView tile = new BriefingTileView("/ctx/briefings/b1", "SYN Mission", "2026-03-01", "Table", null,
                null, "Invented Order", false, 2, null);

        assertThat(render("dcis/fragments/homeBriefings.jte", Map.of("view", new HomeBriefingsView("dcis-home",
                t, "/ctx/", "/ctx/?view=calendar", List.of(tile),
                Paging.of(1, 1, 7, number -> "/ctx/?page=" + number)))))
                .contains("<div id=\"dcis-home\" data-announce=\"7 briefings found\">");
        assertThat(render("dcis/fragments/missionBriefings.jte", Map.of("view", new MissionBriefingsView(
                "dcis-mission", t, "/ctx/m", "/ctx/m?view=calendar", List.of(tile, tile)))))
                .contains("<div id=\"dcis-mission\" data-announce=\"2 briefings found\">");
    }

    @Test
    void aPageHasNoStatusRegionOfItsOwn() {
        assertThat(page(frame(false, null, false))).doesNotContain("id=\"dcis-status\"");
    }
}
