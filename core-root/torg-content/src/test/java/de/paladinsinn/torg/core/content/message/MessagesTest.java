/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.message;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.options.ReducedMotion;
import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import de.paladinsinn.torg.core.test.ui.LayoutRules;
import de.paladinsinn.torg.core.test.ui.UiBrowser;
import de.paladinsinn.torg.core.test.ui.UiDevice;
import de.paladinsinn.torg.core.test.ui.UiTest;
import gg.jte.Content;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

/**
 * The shared messages to users (ADR-024): the severities and their dismissal, the fragments of the toast, the toast
 * region, the bell, and the profile row, the bundles, and in the browser the script {@code /torg/js/messages.js} with the
 * stylesheet {@code /torg/css/messages.css}.
 */
class MessagesTest {
    private static final TemplateEngine ENGINE = TemplateEngine.create(
            new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
            Path.of("target", "jte-messages-test-classes"), ContentType.Html, MessagesTest.class.getClassLoader());
    private static final Function<String, String> TEXT = MessageTexts.forLocale(Locale.UK);
    private static final String LONG_NAME = "Maximiliane Friederike von und zu Sampleton-Placeholder the Third";

    private static String render(final String template, final Map<String, Object> parameters) {
        Map<String, Object> all = new HashMap<>(parameters);
        all.put("text", TEXT);
        StringOutput output = new StringOutput();
        ENGINE.render("torg/messages/" + template + ".jte", all, output);
        return output.toString();
    }

    private static ToastView.ToastViewBuilder toast(final ToastSeverity severity) {
        return ToastView.builder().severity(severity).title("Title").text("Text");
    }

    @Test
    void theBundleIsCompleteInAllFourLanguages() {
        assertThat(ResourceBundleCompleteness.problems(MessageTexts.BUNDLE,
                List.of(Locale.GERMAN, Locale.forLanguageTag("es"), Locale.FRENCH), List.of())).isEmpty();
        assertThat(MessageTexts.forLocale(Locale.GERMAN).apply("messages.close")).isEqualTo("Benachrichtigung schließen");
        assertThat(MessageTexts.forLocale(null).apply("messages.close")).isEqualTo("Close the notification");
        assertThat(TEXT.apply("no.such.key")).isEqualTo("no.such.key");
    }

    @Test
    void informationAndSuccessCloseThemselvesAndEveryOtherToastStays() {
        assertThat(List.of(ToastSeverity.values())).filteredOn(severity -> severity.autoHide(false))
                .containsExactly(ToastSeverity.INFO, ToastSeverity.SUCCESS);
        assertThat(List.of(ToastSeverity.values())).noneMatch(severity -> severity.autoHide(true));
        assertThat(ToastSeverity.INFO.delayMs(false)).isEqualTo(6000);
        assertThat(ToastSeverity.INFO.delayMs(true)).isZero();
        assertThat(ToastSeverity.ERROR.delayMs(false)).isZero();
    }

    @Test
    void aToastNeedsASeverityATitleAndATextAndAnActionALabel() {
        assertThatNullPointerException().isThrownBy(() -> toast(null).build()).withMessage("severity");
        assertThatNullPointerException().isThrownBy(() -> toast(ToastSeverity.INFO).title(null).build())
                .withMessage("title");
        assertThatNullPointerException().isThrownBy(() -> toast(ToastSeverity.INFO).text(null).build())
                .withMessage("text");
        assertThatNullPointerException().isThrownBy(() -> ToastAction.reload(null)).withMessage("label");
    }

    @Test
    void thePlainToastEscapesItsTextsAndHasNoLiveRole() {
        String html = render("toast", Map.of("toast", toast(ToastSeverity.INFO).text("<b>x</b>").build()));

        assertThat(html).contains("class=\"toast torg-toast torg-toast-info border-0 mb-2\"",
                        "data-bs-autohide=\"true\"", "data-bs-delay=\"6000\"", "&lt;b&gt;x&lt;/b&gt;",
                        "aria-label=\"Close the notification\"")
                .doesNotContain("role=", "aria-live", " id=", "data-notification-id", "data-torg-toast-code",
                        "border-top");
    }

    @Test
    void aToastWithAnActionStaysAndShowsWithoutJavaScript() {
        String reload = render("toast", Map.of("toast", toast(ToastSeverity.SUCCESS).id("t1").notificationId("n1")
                .code("done").visible(true).action(ToastAction.reload("Reload")).build()));
        String link = render("toast", Map.of("toast", toast(ToastSeverity.INFO)
                .action(new ToastAction("Log in", "/login", null)).build()));
        String linkWithIcon = render("toast", Map.of("toast", toast(ToastSeverity.INFO)
                .action(new ToastAction("Log in", "/login", "bi-key-fill")).build()));
        String buttonWithoutIcon = render("toast", Map.of("toast", toast(ToastSeverity.INFO)
                .action(new ToastAction("Again", null, null)).build()));

        assertThat(reload).contains("class=\"toast show torg-toast torg-toast-success", "id=\"t1\"",
                "data-notification-id=\"n1\"", "data-torg-toast-code=\"done\"", "data-bs-autohide=\"false\"",
                "data-bs-delay=\"0\"", "data-toast-action=\"reload\"", "bi-arrow-clockwise");
        assertThat(link).contains("href=\"/login\">Log in</a>");
        assertThat(linkWithIcon).contains("<i class=\"bi bi-key-fill me-1\" aria-hidden=\"true\"></i>Log in</a>");
        assertThat(buttonWithoutIcon).contains("data-toast-action=\"reload\">Again</button>");
    }

    @Test
    void theProfileRowNamesTheProfileAndItsTarget() {
        String row = render("profileRow", Map.of("name", "Jane <Doe>", "href", "/me", "id", "own"));
        String withoutLink = render("profileRow", Map.of("name", "Jane", "bell", false));
        String bellOnly = render("profileRow", Map.of());

        assertThat(row).contains("id=\"own\" href=\"/me\"", "<span class=\"torg-profile-name\">Jane &lt;Doe&gt;</span>"
                + "<span class=\"visually-hidden\">(open my profile)</span></a>", "torg-bell dropend\"");
        assertThat(withoutLink).contains("<span class=\"torg-profile-name\">Jane</span></span>")
                .doesNotContain("<a ", "data-notification-bell");
        assertThat(bellOnly).contains("torg-bell-labelled", "<span class=\"ms-1\">Notifications</span>")
                .doesNotContain("torg-profile-button");
    }

    @Test
    void outsideASidebarTheListOfTheRowOpensBelowTheBell() {
        assertThat(render("profileRow", Map.of("name", "Jane", "href", "/me", "inSidebar", false)))
                .contains("torg-bell dropdown\"", "dropdown-menu-end").doesNotContain("dropend");
    }

    @Nested
    @UiTest
    class InTheBrowser {
        private static final String BASE = "http://torg.test/";
        private static final String KEY = "torg.syn.notificationHistory";
        private static final String ASIDE_BELL = "[data-torg-profile-row] [data-notification-bell]";
        private BrowserContext context;
        /** The owner that the pages render; a test changes it for the next page. */
        private String owner = "owner-a";

        @AfterEach
        void close() {
            if (context != null) {
                context.close();
            }
        }

        @Test
        void aToastIsAnnouncedOnceStoredAndMovesTheFocusOnWhenItCloses() {
            Page page = open(UiDevice.DESKTOP, true, "", ToastSeverity.INFO, ToastSeverity.WARNING);

            assertThat(page.locator(".toast.show")).hasCount(2);
            assertThat(page.locator("#live")).hasText("Title INFO: Text INFO Title WARNING: Text WARNING");
            assertThat(page.evaluate("() => document.activeElement === document.body")).isEqualTo(true);
            assertThat(page.evaluate("() => [...document.querySelectorAll('.toast')]"
                    + ".map(t => bootstrap.Toast.getInstance(t)._config).map(c => c.autohide + ':' + c.delay).join()"))
                    .isEqualTo("true:6000,false:6000");

            // The focus moves to the next toast and then to the main landmark, never to the body.
            page.locator(".torg-toast-info .btn-close").focus();
            page.keyboard().press("Enter");
            assertThat(page.locator(".toast")).hasCount(1);
            assertThat(page.locator(".torg-toast-warning .btn-close")).isFocused();
            page.keyboard().press("Enter");
            assertThat(page.locator(".toast")).hasCount(0);
            assertThat(page.locator("#main")).isFocused();

            assertThat(page.locator(ASIDE_BELL + " button").first())
                    .hasAttribute("aria-label", "Notifications (2 unread)");
        }

        @Test
        void aRenderedToastBringsItsDelay() {
            Page page = open(UiDevice.DESKTOP, true, "");
            page.evaluate("html => TorgMessages.append(html)", render("toast", Map.of("toast",
                    toast(ToastSeverity.SUCCESS).before(2).build())));

            assertThat(page.evaluate("() => bootstrap.Toast.getInstance(document.querySelector('.toast'))._config.delay"))
                    .isEqualTo(18000);
        }

        @Test
        void aToastWithoutTheFocusLeavesTheFocusWhereItIs() {
            Page page = open(UiDevice.DESKTOP, true, "", ToastSeverity.ERROR);
            page.locator("#field").focus();

            page.evaluate("() => bootstrap.Toast.getInstance(document.querySelector('.toast')).hide()");

            assertThat(page.locator(".toast")).hasCount(0);
            assertThat(page.locator("#field")).isFocused();
        }

        @Test
        void theBellListsTheMessagesByKeyboardAndClearEmptiesIt() {
            Page page = open(UiDevice.DESKTOP, true, "", ToastSeverity.INFO);
            page.evaluate("() => TorgMessages.show({severity: 'success', title: '<i>T</i>', text: '<b>x</b>',"
                    + " action: {label: 'Go', href: '/there'}})");
            page.evaluate("() => TorgMessages.show({severity: 'unknown', text: '', action: {label: 'Again'}})");
            page.evaluate("() => TorgMessages.show({severity: 'error', text: 'far',"
                    + " action: {label: 'Away', href: '//evil.test/'}})");
            assertThat(page.locator(".toast").nth(2).locator("strong")).hasText("Information");
            Locator bell = page.locator(ASIDE_BELL + " .torg-bell-button");
            bell.focus();
            page.keyboard().press("Enter");

            Locator items = page.locator(ASIDE_BELL + " [data-notification-list] li");
            assertThat(items).hasCount(4);
            assertThat(page.locator("aside")).hasClass("torg-bell-raised");
            assertThat(items.nth(0)).containsText("far");
            assertThat(items.nth(0).locator("a, button")).hasCount(0);
            assertThat(items.nth(1).locator("button")).hasText("Again");
            assertThat(items.nth(2)).containsText("<i>T</i><b>x</b>");
            assertThat(items.nth(2).locator("a")).hasAttribute("href", "/there");
            assertThat(items.nth(2).locator("b")).hasCount(0);
            assertThat(bell).hasAttribute("aria-label", "Notifications");
            assertThat(page.locator(ASIDE_BELL + " .torg-bell-unread")).isHidden();
            // The open list paints above the toasts and the content.
            assertThat(page.evaluate("() => { const r = document.querySelector('[data-torg-profile-row] .dropdown-menu')"
                    + ".getBoundingClientRect(); return !!document.elementFromPoint(r.left + r.width / 2, r.top + 20)"
                    + ".closest('.torg-bell-menu'); }")).isEqualTo(true);

            page.locator(ASIDE_BELL + " [data-notification-clear]").focus();
            page.keyboard().press("Enter");
            assertThat(items).hasCount(0);
            assertThat(page.locator(ASIDE_BELL + " [data-notification-empty]")).isVisible();
            page.keyboard().press("Escape");
            assertThat(page.locator(ASIDE_BELL + " .dropdown-menu")).isHidden();
            assertThat(bell).isFocused();
            assertThat(page.locator("aside")).not().hasClass("torg-bell-raised");
        }

        @Test
        void theHistoryKeepsTwentyEntriesPerApplicationAndASignedOutPageClearsIt() {
            Page page = open(UiDevice.DESKTOP, true, "");
            page.evaluate("() => { sessionStorage.setItem('torg.other.notificationHistory', '[1]');"
                    + " for (let i = 1; i <= 25; i++) { TorgMessages.show({severity: 'info', text: 'm' + i}); }"
                    + " TorgMessages.show({id: 'same', text: 's'}); TorgMessages.show({id: 'same', text: 's'}); }");
            assertThat(page.evaluate("k => JSON.parse(sessionStorage.getItem(k)).entries.map(e => e.message).join()", KEY))
                    .asString().startsWith("m7,").endsWith("m25,s");
            assertThat(page.locator(ASIDE_BELL + " .torg-bell-unread")).hasText("9+");

            page.reload();
            assertThat(page.locator(ASIDE_BELL + " [data-notification-entry]")).hasCount(20);

            page.navigate(BASE + "signed-out");
            assertThat(page.evaluate("k => sessionStorage.getItem(k)", KEY)).isNull();
            assertThat(page.evaluate("() => sessionStorage.getItem('torg.other.notificationHistory')"))
                    .isEqualTo("[1]");
            page.evaluate("() => TorgMessages.show({text: 'x'})");
            assertThat(page.evaluate("k => sessionStorage.getItem(k)", KEY)).isNull();
        }

        @Test
        void anotherUserInTheSameTabNeverSeesTheMessagesOfTheUserBefore() {
            Page page = open(UiDevice.DESKTOP, true, "");
            page.evaluate("() => { TorgMessages.show({text: 'of user a'});"
                    + " sessionStorage.setItem('torg.syn.displayed', '[1]');"
                    + " sessionStorage.setItem('torg.synthetic.other', '1'); }");

            // The same user after a new login keeps the history.
            page.navigate(BASE + "page");
            assertThat(page.locator(ASIDE_BELL + " [data-notification-entry]")).hasCount(1);
            assertThat(page.evaluate("() => sessionStorage.getItem('torg.syn.displayed')")).isEqualTo("[1]");

            // No signed-out page lies between the two users.
            owner = "owner-b";
            page.navigate(BASE + "page");
            assertThat(page.locator(ASIDE_BELL + " [data-notification-entry]")).hasCount(0);
            assertThat(page.locator(ASIDE_BELL + " .torg-bell-unread")).isHidden();
            assertThat(page.evaluate("() => JSON.stringify(sessionStorage)")).asString()
                    .doesNotContain("of user a", "owner-a", "torg.syn.displayed").contains("torg.synthetic.other");
        }

        @Test
        void aHistoryInAnotherFormatIsDiscarded() {
            Page page = open(UiDevice.DESKTOP, true, "");
            for (String old : List.of("[{\"id\":\"1\",\"title\":\"old\"}]", "null", "{\"entries\":[]}",
                    "{\"owner\":\"owner-a\"}")) {
                page.evaluate("([k, v]) => sessionStorage.setItem(k, v)", List.of(KEY, old));
                page.navigate(BASE + "page");
                assertThat(page.locator(ASIDE_BELL + " [data-notification-entry]")).hasCount(0);
                assertThat(page.evaluate("k => sessionStorage.getItem(k)", KEY))
                        .isEqualTo("{\"owner\":\"owner-a\",\"entries\":[]}");
            }
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "  "})
        void withoutAnOwnerTheHistoryStaysOffAndTheToastsShow(final String missing) {
            Page page = open(UiDevice.DESKTOP, true, "");
            page.evaluate("() => TorgMessages.show({text: 'of user a'})");
            owner = missing;
            page.navigate(BASE + "page");
            page.evaluate("() => TorgMessages.show({text: 'new'})");

            assertThat(page.locator(".toast.show")).hasCount(1);
            assertThat(page.locator(ASIDE_BELL + " [data-notification-entry]")).hasCount(0);
            assertThat(page.evaluate("k => sessionStorage.getItem(k)", KEY)).isNull();
        }

        @Test
        void aBrokenOrMissingStorageNeverHidesAToast() {
            Page page = open(UiDevice.DESKTOP, true, "");
            page.evaluate("k => sessionStorage.setItem(k, '{')", KEY);
            page.evaluate("() => TorgMessages.show({text: 'one'})");
            page.evaluate("() => { Storage.prototype.setItem = () => { throw new Error('full'); };"
                    + " Storage.prototype.getItem = () => '{}'; TorgMessages.show({text: 'two'}); }");

            assertThat(page.locator(".toast.show")).hasCount(2);
        }

        @Test
        void messagesOfThePageAndOfASwapBecomeToasts() {
            Page page = open(UiDevice.DESKTOP, true, "<p id=\"m\" data-torg-message=\"success\">Saved\n   it.</p>");

            assertThat(page.locator("#m")).hasCount(0);
            assertThat(page.locator(".torg-toast-success .torg-toast-text")).hasText("Saved it.");
            page.evaluate("() => { document.getElementById('main').insertAdjacentHTML('beforeend',"
                    + " '<div hidden data-torg-message=\"warning\" data-torg-message-title=\"Conflict\">c</div>');"
                    + " document.body.dispatchEvent(new CustomEvent('htmx:after:swap', {bubbles: true})); }");
            assertThat(page.locator(".torg-toast-warning strong")).hasText("Conflict");
            assertThat(page.locator(ASIDE_BELL + " [data-notification-entry]")).hasCount(2);
        }

        @Test
        void theToastsOfAnHtmxAnswerShowAndTheFailureOfTheRequestAddsNone() {
            Page page = open(UiDevice.DESKTOP, true, "<button id=\"b\">b</button>");
            page.evaluate("() => document.getElementById('b').dispatchEvent(new CustomEvent('torg:toasts', {bubbles: true,"
                    + " detail: {toasts: [{severity: 'success', code: 'saved', title: 'Success', text: '<b>Saved</b>'},"
                    + " {severity: 'warning', code: 'limit', title: 'Warning', text: 'Limit'}]}}))");
            page.evaluate("() => document.dispatchEvent(new CustomEvent('torg:toasts'))");
            page.evaluate("() => document.dispatchEvent(new CustomEvent('htmx:finally:request', {detail: {ctx: {"
                    + "swap: 'none', response: {status: 404}, hx: {trigger: '{\"torg:toasts\":{}}'}}}}))");

            assertThat(page.locator(".torg-toast-success[data-torg-toast-code='saved'] .torg-toast-text"))
                    .hasText("<b>Saved</b>");
            assertThat(page.locator(".toast.show")).hasCount(2);
            assertThat(page.locator(ASIDE_BELL + " [data-notification-entry]")).hasCount(2);
        }

        @Test
        void anApplicationCanDropAToastAndHearsOfAShownOne() {
            Page page = open(UiDevice.DESKTOP, true, "");
            page.evaluate("() => { window.shown = [];"
                    + " document.addEventListener('torg:toast', e => {"
                    + "   if (e.target.dataset.notificationId === 'old') { e.preventDefault(); } });"
                    + " document.addEventListener('torg:toast-shown', e => shown.push(e.target.dataset"
                    + ".notificationId)); }");

            assertThat(page.evaluate("() => TorgMessages.show({id: 'old', text: 'o'}) === null")).isEqualTo(true);
            page.evaluate("html => { TorgMessages.append(html); TorgMessages.append(''); }", render("toast",
                    Map.of("toast", toast(ToastSeverity.INFO).notificationId("new").build())));

            assertThat(page.locator(".toast")).hasCount(1);
            assertThat(page.evaluate("() => shown.join()")).isEqualTo("new");
        }

        @Test
        void aFailedRequestShowsOneErrorToastUnlessItsTargetReportsItself() {
            Page page = open(UiDevice.DESKTOP, true, "<div id=\"self\" data-reports-failures></div>");
            String fire = "ctx => { if (ctx && ctx.target) { ctx.target = document.getElementById(ctx.target); }"
                    + " document.dispatchEvent(new CustomEvent('htmx:finally:request', {detail: {ctx}})); }";
            page.evaluate(fire, null);
            page.evaluate(fire, Map.of("response", Map.of("status", 200), "swap", "none"));
            page.evaluate(fire, Map.of("response", Map.of("status", 422), "swap", "innerHTML"));
            page.evaluate(fire, Map.of("status", "error: AbortError"));
            page.evaluate(fire, Map.of("response", Map.of("status", 500), "swap", "none", "target", "self"));
            assertThat(page.locator(".toast")).hasCount(0);

            page.evaluate(fire, Map.of("response", Map.of("status", 500), "swap", "none"));
            page.evaluate(fire, Map.of("status", "error: AbortError", "request",
                    Map.of("signal", Map.of("reason", "timeout"))));
            assertThat(page.locator("[data-torg-toast-code='request-failed']")).hasCount(1);
            assertThat(page.locator("#live")).containsText("Request failed: The request could not be completed.");
        }

        @Test
        void otherScriptsAnnounceThroughTheOneLiveRegion() {
            Page page = open(UiDevice.DESKTOP, true, "");
            assertThat(page.evaluate("() => document.dispatchEvent(new CustomEvent('torg:announce',"
                    + " {cancelable: true, detail: {message: '3 found'}}))")).isEqualTo(false);
            assertThat(page.locator("#live")).hasText("3 found");
            // A newer status replaces the waiting one, but never a toast.
            page.evaluate("() => { TorgMessages.announce('old'); TorgMessages.show({title: 'T', text: 'x'});"
                    + " TorgMessages.announce('new'); }");
            assertThat(page.locator("#live")).hasText("T: x new");
            assertThat(page.evaluate("() => TorgMessages.announce(null) || TorgMessages.announce('  ')"))
                    .isEqualTo(false);
        }

        @Test
        void aReloadActionLoadsThePageAgain() {
            Page page = open(UiDevice.DESKTOP, true, "");
            page.evaluate("() => { window.before = true; TorgMessages.show({text: 'r', action: {label: 'Reload'}}); }");
            page.waitForNavigation(() -> page.locator(".toast [data-toast-action='reload']").click());
            assertThat(page.evaluate("() => window.before === undefined")).isEqualTo(true);
        }

        @Test
        void withoutBootstrapOrWithoutARegionThePageStillWorks() {
            Page page = open(UiDevice.DESKTOP, true, "");
            page.evaluate("() => { window.bootstrap = undefined; TorgMessages.show({text: 'plain'}); }");
            assertThat(page.locator(".toast.show")).hasCount(1);
            assertThat(page.evaluate("() => { document.querySelector('[data-torg-toast-region]').remove();"
                    + " TorgMessages.append('<div class=\"toast\"></div>'); TorgMessages.showPending();"
                    + " document.dispatchEvent(new CustomEvent('htmx:after:swap'));"
                    + " return TorgMessages.show({text: 'x'}) === null && !TorgMessages.announce('x'); }"))
                    .isEqualTo(true);
        }

        @Test
        void reducedMotionSwitchesTheAnimationsOff() {
            Page page = open(UiDevice.DESKTOP, true, "", ToastSeverity.WARNING);
            String animation = "() => getComputedStyle(document.querySelector('.toast')).animationName";
            assertThat(page.evaluate(animation)).isEqualTo("torg-toast-in");
            page.emulateMedia(new Page.EmulateMediaOptions().setReducedMotion(ReducedMotion.REDUCE));
            assertThat(page.evaluate(animation)).isEqualTo("none");
        }

        @Test
        void theDefaultColoursReachTheContrastOfNormalText() {
            Page page = open(UiDevice.DESKTOP, true, "", ToastSeverity.values());

            assertThat((List<?>) page.evaluate("() => { const rgb = c => c.match(/[\\d.]+/g).slice(0, 3).map(Number);"
                    + " const lum = c => { const [r, g, b] = rgb(c).map(v => v / 255)"
                    + ".map(v => v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4);"
                    + " return 0.2126 * r + 0.7152 * g + 0.0722 * b; };"
                    + " return [...document.querySelectorAll('.toast')].map(t => getComputedStyle(t)).filter(s => {"
                    + " const l = [lum(s.color), lum(s.backgroundColor)].sort((x, y) => y - x);"
                    + " return (l[0] + 0.05) / (l[1] + 0.05) < 4.5; }).map(s => s.backgroundColor); }")).isEmpty();
        }

        @ParameterizedTest
        @EnumSource(UiDevice.class)
        void theProfileButtonAndTheBellAreTogetherAsWideAsTheOtherButtons(final UiDevice device) {
            Page page = open(device, true, "", ToastSeverity.INFO);
            BoundingBox other = page.locator("#sign-out").boundingBox();
            BoundingBox profile = page.locator("#own").boundingBox();
            BoundingBox bell = page.locator(ASIDE_BELL + " .torg-bell-button").boundingBox();

            assertThat(profile.width + bell.width).isCloseTo(other.width, within(0.5));
            assertThat(profile.x).isCloseTo(other.x, within(0.5));
            assertThat(bell.x).isCloseTo(profile.x + profile.width, within(0.5));
            assertThat(bell.y).isCloseTo(profile.y, within(0.5));
            assertThat(bell.height).isCloseTo(profile.height, within(0.5)).isGreaterThanOrEqualTo(24);
            assertThat(bell.width).isGreaterThanOrEqualTo(24);
            // The long name is cut off visually, but the accessible name is complete.
            assertThat(page.evaluate("() => { const n = document.querySelector('.torg-profile-name');"
                    + " return n.scrollWidth > n.clientWidth; }")).isEqualTo(true);
            assertThat(page.locator("#own")).hasAccessibleName(LONG_NAME + " (open my profile)");
            LayoutRules.assertNoHorizontalOverflow(page);

            page.locator(ASIDE_BELL + " .torg-bell-button").click();
            LayoutRules.assertInsideViewport(page.locator(ASIDE_BELL + " .torg-bell-menu"));
            BoundingBox alone = page.locator("#alone .torg-bell-button").boundingBox();
            assertThat(alone.width).isCloseTo(other.width, within(0.5));
        }

        private Page open(final UiDevice device, final boolean signedIn, final String content,
                          final ToastSeverity... toasts) {
            context = UiBrowser.shared().newContext(device);
            Page page = context.newPage();
            page.route(BASE + "**", route -> route.fulfill(new Route.FulfillOptions().setStatus(404)));
            page.route(BASE + "page", route -> html(route, page(signedIn, content, toasts)));
            page.route(BASE + "signed-out", route -> html(route, page(false, content)));
            asset(page, "bootstrap.css", "webjars/bootstrap/5.3.9/dist/css/bootstrap.min.css", "text/css");
            asset(page, "bootstrap.js", "webjars/bootstrap/5.3.9/dist/js/bootstrap.bundle.min.js",
                    "application/javascript");
            asset(page, "messages.css", "torg/css/messages.css", "text/css");
            asset(page, "messages.js", "torg/js/messages.js", "application/javascript");
            page.navigate(BASE + "page");
            page.waitForFunction("() => document.readyState === 'complete' && window.TorgMessages");
            return page;
        }

        private String page(final boolean signedIn, final String content, final ToastSeverity... toasts) {
            Content list = output -> {
                for (ToastSeverity severity : toasts) {
                    output.writeContent(render("toast", Map.of("toast", ToastView.builder().severity(severity)
                            .title("Title " + severity).text("Text " + severity).visible(true).build())));
                }
            };
            return """
                    <!doctype html><html lang="en"><head><meta name="viewport" content="width=device-width">
                    <link rel="stylesheet" href="bootstrap.css"><link rel="stylesheet" href="messages.css">
                    <style>aside{position:sticky;top:0;width:17rem;padding:1rem;background:#0a0d12}</style></head>
                    <body><div id="live" class="visually-hidden" role="status"></div>
                    <aside><div class="d-flex flex-column gap-2" style="margin-top:20rem">%s
                    <button id="sign-out" class="btn btn-sm btn-outline-light w-100">Sign Out</button>
                    <div id="alone">%s</div></div></aside>%s
                    <main id="main" tabindex="-1"><input id="field" aria-label="Field">%s</main>
                    <script src="bootstrap.js"></script><script src="messages.js"></script>
                    <script src="messages.js"></script></body></html>""".formatted(
                    signedIn ? render("profileRow", Map.of("name", LONG_NAME, "href", "/me", "id", "own")) : "",
                    signedIn ? render("bell", Map.of("labelled", true)) : "",
                    render("toastRegion", Map.of("id", "toasts", "storageKey", "torg.syn", "history", signedIn, "owner", owner,
                            "live", "live", "main", "main", "toasts", list)), content);
        }

        private static void html(final Route route, final String html) {
            route.fulfill(new Route.FulfillOptions().setStatus(200).setContentType("text/html; charset=utf-8")
                    .setBody(html));
        }

        private static void asset(final Page page, final String name, final String resource, final String type) {
            page.route(BASE + name, route -> {
                try {
                    route.fulfill(new Route.FulfillOptions().setStatus(200).setContentType(type + "; charset=utf-8")
                            .setBody(new ClassPathResource("META-INF/resources/" + resource)
                                    .getContentAsString(StandardCharsets.UTF_8)));
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        }
    }
}
