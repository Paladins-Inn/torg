/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.EditorialEntrySaved;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The toasts about the saved entries of the editorial catalog (ADR-024). */
class EditorialToastListenerTest {
    private static final UUID EDITOR = UUID.fromString("0a000000-0000-4000-8000-00000000000a");
    private static final UUID ENTRY = UUID.fromString("0a000000-0000-4000-8000-00000000000b");

    private final List<Object> published = new ArrayList<>();
    private final EditorialToastListener listener = new EditorialToastListener(published::add);

    @BeforeEach
    void signIn() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("editor", "x",
                List.of(new UserProfileAuthority(EDITOR))));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    private static DomainEvent<?> saved(final boolean created, final UUID editor) {
        return new DomainEvent<>(EditorialEntrySaved.TYPE, new EditorialEntrySaved("spells", ENTRY, created, editor));
    }

    @Test
    void aNewAndAChangedEntryHaveTheirOwnToasts() {
        listener.on(saved(true, EDITOR));
        listener.on(saved(false, EDITOR));

        assertThat(published).containsExactly(UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "editorial-entry-created"),
                UserToastRequested.of(UserToastRequested.Severity.SUCCESS, "editorial-entry-saved"));
        assertThat(listener.text("editorial-entry-created", List.of(), Locale.ENGLISH))
                .contains("The entry is created.");
        assertThat(listener.text("editorial-entry-saved", List.of(), Locale.GERMAN)).contains("The entry is saved.");
        assertThat(listener.text("user-profile.locked", List.of(), Locale.ENGLISH)).isEmpty();
    }

    @Test
    void anotherEventAndAnotherEditorShowNothing() {
        listener.on(new DomainEvent<>("other", "payload"));
        listener.on(saved(false, ENTRY));

        assertThat(published).isEmpty();
    }
}
