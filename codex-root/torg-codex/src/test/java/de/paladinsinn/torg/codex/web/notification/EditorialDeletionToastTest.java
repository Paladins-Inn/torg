/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.torg.codex.application.port.in.EditorialEntryDeleted;
import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** The toast about a deleted entry of the editorial catalog (ADR-024, ADR-025). */
class EditorialDeletionToastTest {
    private static final UUID EDITOR = new UUID(1, 1);

    private final List<Object> published = new ArrayList<>();
    private final EditorialToastListener listener = new EditorialToastListener(published::add);

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void onlyTheEditorWhoDeletedTheEntrySeesTheToast() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("editor", "x",
                List.of(new UserProfileAuthority(EDITOR))));

        listener.on(event(EDITOR));
        listener.on(event(new UUID(1, 2)));

        assertThat(published).containsExactly(UserToastRequested.of(UserToastRequested.Severity.SUCCESS,
                "editorial-entry-deleted"));
        assertThat(listener.text("editorial-entry-deleted", List.of(), Locale.ENGLISH)).contains("The entry is deleted.");
    }

    private static DomainEvent<?> event(final UUID editor) {
        return new DomainEvent<>(EditorialEntryDeleted.TYPE, new EditorialEntryDeleted("factions",
                mock(CatalogEntry.class), 1, editor));
    }
}
