/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.AttributeField;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Csrf;
import de.paladinsinn.torg.core.test.i18n.ResourceBundleCompleteness;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.DefaultCsrfToken;

import java.time.Period;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The texts, the settings, the layout hook, and the view models of the shared profile pages (ADR-044, ADR-064). */
class UserProfileWebSupportTest {
    private final UserProfileTexts en = WebFixtures.EN;

    @Test
    void theBundlesAreCompleteInAllFourLanguages() {
        assertThat(ResourceBundleCompleteness.problems(UserProfileTexts.BUNDLE,
                List.of(Locale.GERMAN, Locale.forLanguageTag("es"), Locale.FRENCH), List.of())).isEmpty();
    }

    @Test
    void theTextsFollowTheLanguageAndFallBackToEnglish() {
        assertThat(UserProfileTexts.forLocale(Locale.GERMAN).text("user-profile.list.title"))
                .isEqualTo("Benutzerprofile");
        assertThat(UserProfileTexts.forLocale(Locale.FRENCH).text("user-profile.list.title"))
                .isEqualTo("Profils d’utilisateur");
        assertThat(UserProfileTexts.forLocale(Locale.forLanguageTag("es-ES")).text("user-profile.list.title"))
                .isEqualTo("Perfiles de usuario");
        assertThat(UserProfileTexts.forLocale(Locale.JAPANESE).text("user-profile.list.title"))
                .isEqualTo("User profiles");
        assertThat(UserProfileTexts.forLocale(null).locale()).isEqualTo(Locale.ROOT);
    }

    @Test
    void theTextsFormatTheirArgumentsAndReturnUnknownKeys() {
        assertThat(en.text("user-profile.paging.summary", 1, 2, 3)).isEqualTo("Page 1 of 2 (3 entries)");
        assertThat(en.text("unknown.key")).isEqualTo("unknown.key");
        assertThat(en.has(null)).isFalse();
        assertThat(en.has("user-profile.list.title")).isTrue();
    }

    @Test
    void rolesFamiliesAndFieldsHaveLabelsOrTheirNames() {
        assertThat(en.role("admin")).isEqualTo("Administrator");
        assertThat(en.role("editors/SYN1")).isEqualTo("Editor of SYN1");
        assertThat(en.role("factions/x")).isEqualTo("factions/x");
        assertThat(en.role("/odd")).isEqualTo("/odd");
        assertThat(en.role("unknown")).isEqualTo("unknown");
        assertThat(en.family("editors")).isEqualTo("Editors");
        assertThat(en.family("factions")).isEqualTo("factions");
        assertThat(en.field("email")).isEqualTo("Email address");
        assertThat(en.field("pronouns")).isEqualTo("pronouns");
    }

    @Test
    void theSettingsStripATrailingSlashAndNeedAPositivePageSize() {
        assertThat(new UserProfileWebSettings("/profiles/", "v", "/login", "X-API-Key", "/link", 5).basePath())
                .isEqualTo("/profiles");
        assertThatThrownBy(() -> new UserProfileWebSettings("/p", "v", "/login", "X-API-Key", "/link", 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theLayoutHookNeedsAllParts() {
        assertThatThrownBy(() -> new UserProfilePage(null, UserProfilePage.Kind.LIST, "v", en))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new UserProfilePage("t", null, "v", en)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new UserProfilePage("t", UserProfilePage.Kind.LIST, null, en))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new UserProfilePage("t", UserProfilePage.Kind.LIST, "v", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void theCsrfTokenComesFromTheRequest() {
        var request = new MockHttpServletRequest();
        assertThat(UserProfileViews.csrf(request)).isNull();

        request.setAttribute(CsrfToken.class.getName(), new DefaultCsrfToken("X-CSRF", "_csrf", "t1"));

        assertThat(UserProfileViews.csrf(request)).isEqualTo(new Csrf("_csrf", "t1"));
    }

    @Test
    void theMessagesFormatPeriodsListsAndNumbers() {
        var views = WebFixtures.views(true);

        assertThat(views.messages(List.of(Violation.of("tier", Violation.NOT_ALLOWED, List.of("bronze", "gold")),
                Violation.of("expires", Violation.EXPIRY_TOO_LATE, Period.ofMonths(3)),
                Violation.of("rateLimit", Violation.RATE_LIMIT_RANGE, 100_000)), en))
                .containsExactly("tier must be one of: bronze, gold.",
                        "Expires is too late: a key may live at most 3 months.",
                        "Rate limit must be -1 or between 1 and 100,000.");
    }

    @Test
    void anEnumAttributeIsASelectWithAnEmptyChoice() {
        var views = WebFixtures.views(true);
        var request = new MockHttpServletRequest();

        var form = views.form(request, WebFixtures.other().toBuilder().attributes(java.util.Map.of()).build(), en,
                null, List.of(Violation.of("tier", Violation.REQUIRED)),
                WebFixtures.profilePolicy().extensions().definitions());

        assertThat(form.attributes()).extracting(AttributeField::name).containsExactly("pronouns", "tier");
        AttributeField tier = form.attributes().get(1);
        assertThat(tier.select()).isTrue();
        assertThat(tier.invalid()).isTrue();
        assertThat(tier.options()).extracting(UserProfileViewModels.Option::selected).containsExactly(true, false,
                false);
        assertThat(form.attributes().getFirst().select()).isFalse();
    }

    @Test
    void anUnknownTimeZoneSelectsUtcInTheChoice() {
        var views = WebFixtures.views(true);

        var form = views.form(new MockHttpServletRequest(), WebFixtures.owner(), en,
                new UserProfileViews.ProfileFormInput(1L, "n", false, "Mars/Base", null), List.of(),
                WebFixtures.profilePolicy().extensions().definitions());

        assertThat(form.zones()).noneMatch(UserProfileViewModels.Option::selected);
        assertThat(form.attributes().getFirst().value()).isEmpty();
    }

    @Test
    void anExtensionTabWithoutMessagesUsesItsKey() {
        var views = new UserProfileViews(WebFixtures.access(true), WebFixtures.lifetime(),
                WebFixtures.settings(), WebFixtures.time(), List.of(WebFixtures.extension()), WebFixtures.CLOCK, null);
        var owner = new SecurityCaller(WebFixtures.OWNER_ID, WebFixtures.ISSUER, "owner", Set.of());

        var detail = views.detail(new MockHttpServletRequest(), WebFixtures.owner(), owner, en, null, List.of(), null,
                java.util.Map.of());

        assertThat(detail.tabs()).extracting(UserProfileViewModels.Tab::label).contains("app.tab.factions");
    }

    @Test
    void theListOfANonAdminOffersTheFixedRolesAndNoStateFilter() {
        var views = WebFixtures.views(true);
        var chief = new SecurityCaller(WebFixtures.CHIEF_ID, WebFixtures.ISSUER, "chief", Set.of("chief-editor"));

        var list = views.list(new MockHttpServletRequest(), UserProfileFilter.ACTIVE,
                new Page<>(List.of(), 0, 20, 0), chief, en);

        assertThat(list.roles()).extracting(UserProfileViewModels.Option::value)
                .containsExactly("", "admin", "chief-editor");
        assertThat(list.paging().nextUrl()).isNull();
        assertThat(list.lean()).isTrue();
    }

    @Test
    void theCreatedKeyHidesItsSecret() {
        var view = new UserProfileViewModels.ApiKeyCreatedView("secret", "torg_a", "d", "r", "e", "h", "b");

        assertThat(view.toString()).contains("torg_a").doesNotContain("secret,");
    }

    @Test
    void theAdminSeesAPrivateProfileOnHoldAndTheLockedOwnerGetsNoCode() {
        var views = WebFixtures.views(true);
        var admin = new SecurityCaller(WebFixtures.ADMIN_ID, WebFixtures.ISSUER, "admin", Set.of("admin"));
        var owner = new SecurityCaller(WebFixtures.OWNER_ID, WebFixtures.ISSUER, "owner", Set.of());
        var profile = WebFixtures.owner().toBuilder().publiclyVisible(false).retentionHold(true)
                .locked(WebFixtures.NOW).build();

        var byAdmin = views.detail(new MockHttpServletRequest(), profile, admin, en, null, List.of(), null,
                java.util.Map.of());
        var byOwner = views.detail(new MockHttpServletRequest(), profile, owner, en, null, List.of(), null,
                java.util.Map.of());

        assertThat(byAdmin.facts()).extracting(UserProfileViewModels.Fact::value).contains("Private", "Yes");
        assertThat(byOwner.discord().issueAction()).isNull();
    }

    @Test
    void anAdminWithoutGrantsStillReloadsTheRoles() {
        var policy = new de.paladinsinn.torg.core.security.domain.RolePolicy(WebFixtures.catalogue(), java.util.Map.of(),
                List.of(), "admin", List.of());
        var views = new UserProfileViews(new de.paladinsinn.torg.core.security.application.port.in.ProfileAccess(policy),
                WebFixtures.lifetime(), WebFixtures.settings(), WebFixtures.time(),
                List.of(), WebFixtures.CLOCK, null);
        var admin = new SecurityCaller(WebFixtures.ADMIN_ID, WebFixtures.ISSUER, "admin", Set.of("admin"));

        var detail = views.detail(new MockHttpServletRequest(), WebFixtures.other(), admin, en, null, List.of(), null,
                java.util.Map.of());

        assertThat(detail.roleForm().changesRoles()).isFalse();
        assertThat(detail.roleForm().reloadAction()).isNotNull();
    }

    @Test
    void theFormOfAManualEntryCarriesTheCsrfTokenAndTheRefusedText() {
        var request = new MockHttpServletRequest();
        request.setAttribute(CsrfToken.class.getName(), new DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "token-1"));

        var form = WebFixtures.views(true).history(request, WebFixtures.OWNER_ID, new Page<>(List.of(), 0, 20, 0),
                java.util.EnumSet.of(de.paladinsinn.torg.core.security.domain.HistoryVisibility.PRIVATE), "SYN refused",
                List.of(), en).form();

        assertThat(form.csrfName()).isEqualTo("_csrf");
        assertThat(form.csrfToken()).isEqualTo("token-1");
        assertThat(form.data()).isEqualTo("SYN refused");
    }

    @Test
    void theHistoryPagesAndKnowsSystemEvents() {
        var views = WebFixtures.views(true);
        var event = new de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent(java.util.UUID.randomUUID(),
                WebFixtures.OWNER_ID, null, de.paladinsinn.torg.core.security.domain.ProfileHistoryType.CREATED, null,
                WebFixtures.NOW);

        var history = views.history(new MockHttpServletRequest(), WebFixtures.OWNER_ID,
                new Page<>(List.of(event), 1, 1, 3), en);

        assertThat(history.rows().getFirst().author()).isNull();
        assertThat(history.paging().newer()).endsWith("/history?page=1");
        assertThat(history.paging().older()).endsWith("/history?page=3");
    }

    @Test
    void anExtensionTabMayUseALabelOfTheBundle() {
        var extension = new de.paladinsinn.torg.core.security.application.port.out.ProfileExtension() {
            @Override
            public List<Violation> violationsOf(final de.paladinsinn.torg.core.security.domain.UserProfile profile,
                                                final de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition
                                                        definition, final String value) {
                return List.of();
            }

            @Override
            public List<ProfilePageFragment> fragments() {
                return List.of(new ProfilePageFragment("extra", "app/extra", "user-profile.tab.details"));
            }
        };
        var views = new UserProfileViews(WebFixtures.access(true), WebFixtures.lifetime(),
                WebFixtures.settings(), WebFixtures.time(), List.of(extension), WebFixtures.CLOCK,
                WebFixtures.messages());
        var owner = new SecurityCaller(WebFixtures.OWNER_ID, WebFixtures.ISSUER, "owner", Set.of());

        var detail = views.detail(new MockHttpServletRequest(), WebFixtures.owner(), owner, en, null, List.of(), null,
                java.util.Map.of());

        assertThat(detail.tabs()).filteredOn(tab -> tab.id().equals("extra"))
                .extracting(UserProfileViewModels.Tab::label).containsExactly("Details");
    }

    @Test
    void theInputsCopyTheirCollections() {
        assertThat(new UserProfileViews.ApiKeyInput("d", null, "", "").roles()).isEmpty();
        var errors = new UserProfileViews.FormErrors();
        errors.add("expires", "bad");
        assertThat(errors.has("expires")).isTrue();
        assertThat(errors.has("roles")).isFalse();
        assertThat(errors.isEmpty()).isFalse();
    }
}
