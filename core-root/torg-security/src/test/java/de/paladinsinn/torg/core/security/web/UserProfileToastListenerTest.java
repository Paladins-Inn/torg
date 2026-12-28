/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.event.RoleChangeCause;
import de.paladinsinn.torg.core.security.domain.event.UserProfileChanged;
import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRenamed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static de.paladinsinn.torg.core.security.web.WebFixtures.NOW;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OTHER_ID;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OWNER_ID;
import static org.assertj.core.api.Assertions.assertThat;

/** The toasts about the changes of a user profile, for the user who made them (ADR-024, ADR-064). */
class UserProfileToastListenerTest {
    private final List<UserToastRequested> toasts = new ArrayList<>();
    private final UserProfileToastListener listener = new UserProfileToastListener(toasts::add);

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext().setAuthentication(WebFixtures.ownerUser());
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    private static UserProfileRolesChanged roles(final RoleChangeCause cause, final UUID actor) {
        return new UserProfileRolesChanged(OTHER_ID, Set.of("a"), Set.of(), cause, actor, NOW);
    }

    @Test
    void theKindOfTheChangeNamesTheCode() {
        listener.on(new UserProfileChanged(OWNER_ID, ProfileHistoryType.MODIFIED, OWNER_ID, NOW));
        listener.on(new UserProfileChanged(OTHER_ID, ProfileHistoryType.RETENTION_HOLD_SET, OWNER_ID, NOW));
        listener.on(roles(RoleChangeCause.CHANGED, OWNER_ID));
        listener.on(new UserProfileClosed(OTHER_ID, Set.of(), OWNER_ID, NOW));

        assertThat(toasts).containsExactly(UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "user-profile.profile-saved"),
                UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "user-profile.hold-set"),
                UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "user-profile.roles-saved"),
                UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "user-profile.closed"));
    }

    @Test
    void aConsequenceAndASynchronisationShowNothing() {
        listener.on(new UserProfileRenamed(OWNER_ID, "New", OWNER_ID, NOW));
        listener.on(roles(RoleChangeCause.SYNCHRONIZED, OWNER_ID));
        listener.on(new UserProfileChanged(OWNER_ID, ProfileHistoryType.CREATED, OWNER_ID, NOW));

        assertThat(toasts).isEmpty();
    }

    @Test
    void aChangeOfTheSystemOrOfAnotherUserShowsNothing() {
        listener.on(roles(RoleChangeCause.CHANGED, null));
        listener.on(new UserProfileClosed(OWNER_ID, Set.of(), OTHER_ID, NOW));
        SecurityContextHolder.clearContext();
        listener.on(roles(RoleChangeCause.CHANGED, OWNER_ID));

        assertThat(toasts).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void everyCodeHasItsTextInEveryLanguage(final Language language) {
        Stream.of(UserProfileToastListener.CHANGES.values(), UserProfileToastListener.ROLES.values(),
                List.of(UserProfileToastListener.CLOSED)).flatMap(codes -> codes.stream()).forEach(code ->
                assertThat(listener.text("user-profile." + code, List.of(), language.locale)).as(code).isPresent()
                        .get().asString().endsWith("."));
        assertThat(listener.text("history-entry-missing", List.of(), language.locale)).isPresent().get().asString()
                .endsWith(".");
        assertThat(listener.text("user-profile.unknown", List.of(), language.locale)).isEmpty();
        assertThat(listener.text("mission-saved", List.of(), language.locale)).isEmpty();
    }

    enum Language {
        EN("en"), DE("de"), FR("fr"), ES("es");

        private final Locale locale;

        Language(final String tag) {
            this.locale = Locale.forLanguageTag(tag);
        }
    }
}
