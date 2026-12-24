/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.UserProfileListView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The view models of the user profile pages (ADR-056): paging with the filter, and blocked profiles the viewer may not
 * see show as hidden. All profiles are synthetic.
 */
class UserProfileViewMapperTest {
    private final MessageLocalizer t = TestLocalizer.create();
    private final UserProfileViewMapper mapper = new UserProfileViewMapper(t, mock(HistoryQuery.class));
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "syn-judge", null, "/ctx/user-profile", List.of());
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void theMiddlePageLinksBothNeighboursWithTheFilter() {
        UserProfileListView view = mapper.list(frame, new UserProfileFilter(UserRole.COMMANDER, true), true,
                new Page<>(List.of(), 1, 20, 45), new OperativeCaller("syn-judge", Set.of("JUDGE")));

        assertThat(view.paging().page()).isEqualTo(2);
        assertThat(view.paging().pages()).isEqualTo(3);
        assertThat(view.paging().previousUrl()).isEqualTo("/ctx/user-profile?role=commander&includeDeleted=true&view=tiles&page=1");
        assertThat(view.paging().nextUrl()).isEqualTo("/ctx/user-profile?role=commander&includeDeleted=true&view=tiles&page=3");
        assertThat(view.listUrl()).isEqualTo("/ctx/user-profile?role=commander&includeDeleted=true&page=1");
        assertThat(view.mayIncludeDeleted()).isTrue();
    }

    @Test
    void aBlockedProfileTheViewerMayNotSeeShowsItsIdOnly() {
        UserProfile profile = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub", "syn-owner",
                "SYN Owner", null, Set.of(), Clock.systemUTC()).toBuilder().version(1).build();
        UUID hidden = UUID.randomUUID();
        OperativeCaller owner = new OperativeCaller("syn-owner", Set.of("HANDLER"),
                "https://sso.example.invalid/realms/syn", "sub", null);

        var detail = mapper.detail(frame, profile, List.of(new BlacklistEntry(hidden, null)), owner, null, null,
                null, null, List.of());
        var form = mapper.form(frame, profile, List.of(new BlacklistEntry(hidden, null)), null, List.of());

        assertThat(detail.blacklist()).containsExactly("Hidden user profile " + hidden);
        assertThat(form.blacklist()).singleElement().satisfies(option ->
                assertThat(option.label()).isEqualTo("Hidden user profile " + hidden));
    }

    private UserProfile commanderProfile() {
        return UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub", "syn-commander",
                "SYN Commander", null, Set.of(UserRole.HANDLER, UserRole.COMMANDER), Clock.systemUTC()).toBuilder()
                .version(1)
                .id(UUID.fromString("90000000-0000-4000-8000-0000000000c1")).build();
    }

    @Test
    void theCommanderTabIsForTheCommanderAndTheManagersOnly() {
        UserProfile profile = commanderProfile();
        OperativeCaller own = new OperativeCaller("syn-commander", Set.of("COMMANDER"), profile.getId());
        OperativeCaller judge = new OperativeCaller("syn-judge", Set.of("JUDGE"));
        OperativeCaller other = new OperativeCaller("syn-other", Set.of("HANDLER"));

        var asOwner = mapper.detail(frame, profile, List.of(), own, null, null, "commander", null, List.of());
        assertThat(asOwner.hasCommanderTabs()).isTrue();
        assertThat(asOwner.briefingsUrl()).isEqualTo("/ctx/user-profile/" + profile.getId() + "/briefings");
        assertThat(asOwner.reportsUrl()).isEqualTo("/ctx/user-profile/" + profile.getId() + "/reports");
        // The former tab name commander opens the Missions tab, so old links keep working.
        assertThat(asOwner.activeTab()).isEqualTo("briefings");
        assertThat(asOwner.active("briefings")).isTrue();
        assertThat(asOwner.active("details")).isFalse();

        assertThat(mapper.detail(frame, profile, List.of(), judge, null, null, null, null, List.of()).hasCommanderTabs())
                .isTrue();
        var asOther = mapper.detail(frame, profile, List.of(), other, null, null, "commander", null, List.of());
        assertThat(asOther.hasCommanderTabs()).isFalse();
        assertThat(asOther.briefingsUrl()).isNull();
        assertThat(asOther.activeTab()).isEqualTo("details");
        assertThat(mapper.detail(frame, profile, List.of(), OperativeCaller.anonymous(), null, null, null, null, List.of())
                .hasCommanderTabs()).isFalse();
    }

    @Test
    void theMissionsAndTheReportsTabOpenDirectly() {
        UserProfile profile = commanderProfile();
        OperativeCaller own = new OperativeCaller("syn-commander", Set.of("COMMANDER"), profile.getId());

        assertThat(mapper.detail(frame, profile, List.of(), own, null, null, "briefings", null, List.of())
                .activeTab()).isEqualTo("briefings");
        assertThat(mapper.detail(frame, profile, List.of(), own, null, null, "reports", null, List.of())
                .activeTab()).isEqualTo("reports");
        // A viewer without the commander tabs gets the details for both.
        OperativeCaller other = new OperativeCaller("syn-other", Set.of("HANDLER"));
        assertThat(mapper.detail(frame, profile, List.of(), other, null, null, "reports", null, List.of())
                .activeTab()).isEqualTo("details");
    }

    @Test
    void theTabsFollowTheRolesOfTheProfileNotThoseOfTheViewer() {
        UserProfile handlerOnly = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub3", "syn-handler",
                "SYN Handler", null, Set.of(UserRole.HANDLER), Clock.systemUTC()).toBuilder().version(1)
                .id(UUID.fromString("90000000-0000-4000-8000-0000000000c3")).build();
        OperativeCaller commanderViewer = new OperativeCaller("syn-viewer", Set.of("COMMANDER", "ORGA"),
                UUID.fromString("90000000-0000-4000-8000-0000000000c4"));

        var detail = mapper.detail(frame, handlerOnly, List.of(), commanderViewer, null, null, null, null, List.of());

        assertThat(detail.hasCommanderTabs()).isFalse();
        assertThat(detail.hasHandlerTab()).isTrue();
        assertThat(UserProfileViewMapper.commanderTabs(commanderProfile(), commanderViewer)).isTrue();
    }

    @Test
    void aProfileWithoutTheRoleHandlerHasNoHandlerTab() {
        UserProfile profile = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub5", "syn-former",
                "SYN Former", null, Set.of(UserRole.COMMANDER), Clock.systemUTC()).toBuilder().version(1)
                .id(UUID.fromString("90000000-0000-4000-8000-0000000000c5")).build();

        var detail = mapper.detail(frame, profile, List.of(), OperativeCaller.anonymous(), null, null, "handler",
                null, List.of());

        assertThat(detail.hasHandlerTab()).isFalse();
        assertThat(detail.activeTab()).isEqualTo("details");
    }

    @Test
    void theCommanderTabNeedsTheCommanderRole() {
        UserProfile profile = UserProfile.newFor("https://sso.example.invalid/realms/syn", "sub2", "syn-plain",
                "SYN Plain", null, Set.of(), Clock.systemUTC()).toBuilder().version(1)
                .id(UUID.fromString("90000000-0000-4000-8000-0000000000c2")).build();

        var detail = mapper.detail(frame, profile, List.of(), new OperativeCaller("x", Set.of("ADMIN"),
                profile.getId()), null, null, "commander", null, List.of());

        assertThat(detail.hasCommanderTabs()).isFalse();
        assertThat(detail.activeTab()).isEqualTo("details");
    }

    @Test
    void theHandlerTabShowsTheOperativesAndCanBeTheFirstTab() {
        UserProfile profile = commanderProfile();

        var detail = mapper.detail(frame, profile, List.of(), OperativeCaller.anonymous(), null, null, "handler",
                null, List.of());

        assertThat(detail.hasHandlerTab()).isTrue();
        assertThat(detail.operativesUrl()).isEqualTo("/ctx/user-profile/" + profile.getId() + "/operatives");
        assertThat(detail.hasOperativesTab()).isTrue();
        assertThat(detail.activeTab()).isEqualTo("operatives");
        assertThat(mapper.detail(frame, profile, List.of(), OperativeCaller.anonymous(), null, null, "unknown",
                null, List.of()).activeTab()).isEqualTo("details");
    }

    @Test
    void theCommanderFactionsShowOnlyOnTheCommanderTab() {
        UserProfile profile = commanderProfile();
        OperativeCaller own = new OperativeCaller("syn-commander", Set.of("COMMANDER"), profile.getId());
        var choice = new de.paladinsinn.torg.dcis.web.model.CommanderFactionsView(true, "/ctx/x", 1, List.of());

        assertThat(mapper.detail(frame, profile, List.of(), own, null, null, null, choice, List.of())
                .commanderFactions()).isSameAs(choice);
        assertThat(mapper.detail(frame, profile, List.of(), OperativeCaller.anonymous(), null, null, null, choice,
                List.of()).commanderFactions()).isNull();
    }
}
