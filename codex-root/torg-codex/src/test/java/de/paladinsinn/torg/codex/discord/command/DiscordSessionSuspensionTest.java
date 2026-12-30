/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.command;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.ResolvedEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.discord.card.DiscordCardMapper;
import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A registration of the bot ends as soon as the Discord account is linked to a locked or closed user profile, and so do
 * the cached autocomplete entries of its owned content (ADR-038, ADR-064).
 */
class DiscordSessionSuspensionTest {
    private static final String USER = "123456789012345678";
    private static final Authentication OWNER = new TestingAuthenticationToken("owner", null, "ROLE_core-rulebook");

    private final AtomicBoolean suspended = new AtomicBoolean();
    private final DiscordSessionRegistry sessions = new DiscordSessionRegistry(Duration.ofHours(12), () -> 0L,
            discordUserId -> USER.equals(discordUserId) && suspended.get());

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aRegistrationEndsWhenTheLinkedProfileIsSuspended() {
        List<String> ended = new ArrayList<>();
        sessions.addSuspensionListener(ended::add);
        sessions.register(USER, OWNER);
        sessions.register("2", OWNER);

        assertThat(sessions.find(USER)).contains(OWNER);
        suspended.set(true);

        assertThat(sessions.find(USER)).isEmpty();
        assertThat(sessions.find(USER)).as("ended once").isEmpty();
        assertThat(sessions.find("2")).as("another user keeps the registration").contains(OWNER);
        assertThat(sessions.find("3")).as("no registration").isEmpty();
        assertThat(ended).containsExactly(USER);
        assertThat(sessions.size()).isEqualTo(1);
    }

    @Test
    void aFailedCheckKeepsTheRegistration() {
        DiscordSessionRegistry failing = new DiscordSessionRegistry(Duration.ofHours(12), () -> 0L, discordUserId -> {
            throw new IllegalStateException("profiles unavailable");
        });
        failing.register(USER, OWNER);

        assertThat(failing.find(USER)).contains(OWNER);
    }

    @Test
    void theAutocompleteOfASuspendedUserShowsNoCachedOwnedEntries() {
        CatalogBrowseQuery browseQuery = mock(CatalogBrowseQuery.class);
        TransactionOperations readOnly = new TransactionOperations() {
            @Override
            public <T> T execute(final TransactionCallback<T> action) {
                return action.doInTransaction(null);
            }
        };
        DiscordCatalogService service = new DiscordCatalogService(browseQuery, mock(DiscordCardMapper.class),
                sessions, readOnly, () -> 0L);
        AtomicReference<Authentication> seen = new AtomicReference<>();
        when(browseQuery.browse(eq(CatalogArea.SPELL), any())).thenAnswer(invocation -> {
            seen.set(SecurityContextHolder.getContext().getAuthentication());
            return browseResult(List.of(resolved("Frost", "frost")));
        });
        sessions.register(USER, OWNER);

        service.autocomplete(USER, CatalogArea.SPELL, "");
        assertThat(seen.get()).isSameAs(OWNER);
        suspended.set(true);
        service.autocomplete(USER, CatalogArea.SPELL, "");

        verify(browseQuery, times(2)).browse(eq(CatalogArea.SPELL), any());
        assertThat(seen.get()).as("the second read is anonymous").isNull();
    }

    private static ResolvedEntry resolved(final String name, final String slug) {
        CatalogEntry entry = mock(CatalogEntry.class);
        when(entry.name()).thenReturn(name);
        return new ResolvedEntry(entry, slug);
    }

    private static CatalogBrowseResult browseResult(final List<ResolvedEntry> entries) {
        return new CatalogBrowseResult(CatalogArea.SPELL, null, entries, entries.size(), List.of(), Map.of(),
                new CatalogFilterCriteria(null, Set.of(), Map.of(), null, null, null, Set.of()));
    }
}
