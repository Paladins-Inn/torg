/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.command;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.ResolvedEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.discord.card.DiscordCard;
import de.paladinsinn.torg.codex.discord.card.DiscordCardMapper;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Choice;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Embed;
import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Catalog reads of Discord users run in a read-only transaction inside the requester's security scope (ADR-038).
 */
@ExtendWith(MockitoExtension.class)
class DiscordCatalogServiceTest {

    @Mock
    private CatalogBrowseQuery browseQuery;

    @Mock
    private DiscordCardMapper cardMapper;

    private final DiscordSessionRegistry sessions = new DiscordSessionRegistry(Duration.ofHours(12), () -> 0L);
    private final AtomicInteger transactions = new AtomicInteger();
    private final AtomicLongTicker ticker = new AtomicLongTicker();
    private DiscordCatalogService service;

    @BeforeEach
    void setUp() {
        TransactionOperations readOnly = new TransactionOperations() {
            @Override
            public <T> T execute(final TransactionCallback<T> action) {
                transactions.incrementAndGet();
                return action.doInTransaction(null);
            }
        };
        service = new DiscordCatalogService(browseQuery, cardMapper, sessions, readOnly, ticker::read);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void showRendersTheDetailAsTheRegisteredUserInsideATransaction() {
        Authentication alice = new TestingAuthenticationToken("alice", null, "ROLE_sourcebook-aysle");
        sessions.register("1", alice);
        CatalogDetailResult result = new CatalogDetailResult.Absent(CatalogArea.SPELL);
        DiscordCard card = DiscordCard.single(DiscordCard.Kind.ABSENT, new Embed("x", null, null, null, null, null));
        AtomicReference<Authentication> seen = new AtomicReference<>();
        when(browseQuery.findDetail(CatalogArea.SPELL, "fireball")).thenAnswer(invocation -> {
            seen.set(SecurityContextHolder.getContext().getAuthentication());
            return result;
        });
        when(cardMapper.toCard(result)).thenReturn(card);

        assertThat(service.show("1", CatalogArea.SPELL, "fireball")).isSameAs(card);
        assertThat(seen.get()).isSameAs(alice);
        assertThat(transactions).hasValue(1);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void showRunsAnonymouslyForUnregisteredUsers() {
        AtomicReference<Authentication> seen = new AtomicReference<>(new TestingAuthenticationToken("x", null));
        when(browseQuery.findDetail(CatalogArea.SPELL, "fireball")).thenAnswer(invocation -> {
            seen.set(SecurityContextHolder.getContext().getAuthentication());
            return new CatalogDetailResult.Absent(CatalogArea.SPELL);
        });

        service.show("2", CatalogArea.SPELL, "fireball");

        assertThat(seen.get()).isNull();
    }

    @Test
    void listPassesCosmAndSearchAsFilterCriteria() {
        Embed embed = new Embed("Spells", null, null, null, null, null);
        CatalogBrowseResult result = browseResult(List.of());
        when(browseQuery.browse(eq(CatalogArea.SPELL), any())).thenReturn(result);
        when(cardMapper.toList(CatalogArea.SPELL, List.of())).thenReturn(embed);

        assertThat(service.list("1", CatalogArea.SPELL, "aysle", "fire")).isSameAs(embed);
        assertThat(service.list("1", CatalogArea.SPELL, null, null)).isSameAs(embed);

        ArgumentCaptor<CatalogFilterCriteria> criteria = ArgumentCaptor.forClass(CatalogFilterCriteria.class);
        verify(browseQuery, times(2)).browse(eq(CatalogArea.SPELL), criteria.capture());
        assertThat(criteria.getAllValues().get(0).cosms()).containsExactly("aysle");
        assertThat(criteria.getAllValues().get(0).query()).isEqualTo("fire");
        assertThat(criteria.getAllValues().get(1).cosms()).isEmpty();
        assertThat(criteria.getAllValues().get(1).query()).isEmpty();
        assertThat(transactions).hasValue(2);
    }

    @Test
    void autocompleteFiltersCachedEntriesCaseInsensitivelyAndCapsChoices() {
        List<ResolvedEntry> entries = new ArrayList<>();
        IntStream.range(0, 30).forEach(index -> entries.add(resolved("Fire Spell " + index, "fire-spell-" + index)));
        entries.add(resolved("Frost", "frost"));
        entries.add(resolved("F".repeat(120), "long-name"));
        when(browseQuery.browse(eq(CatalogArea.SPELL), any())).thenReturn(browseResult(entries));

        List<Choice> fire = service.autocomplete("1", CatalogArea.SPELL, " FIRE ");
        List<Choice> frost = service.autocomplete("1", CatalogArea.SPELL, "fro");
        List<Choice> all = service.autocomplete("1", CatalogArea.SPELL, null);

        assertThat(fire).hasSize(DiscordCatalogService.MAX_CHOICES)
                .allMatch(choice -> choice.value().startsWith("fire-spell-"));
        assertThat(frost).containsExactly(new Choice("Frost", "frost"));
        assertThat(all).hasSize(DiscordCatalogService.MAX_CHOICES);
        List<Choice> longName = service.autocomplete("1", CatalogArea.SPELL, "fff");
        assertThat(longName).singleElement().satisfies(choice -> {
            assertThat(choice.name()).hasSize(100).endsWith("…");
            assertThat(choice.value()).isEqualTo("long-name");
        });
        verify(browseQuery, times(1)).browse(eq(CatalogArea.SPELL), any());
    }

    @Test
    void forgetDropsOnlyTheCachedEntriesOfThatUser() {
        CatalogBrowseResult frost = browseResult(List.of(resolved("Frost", "frost")));
        when(browseQuery.browse(eq(CatalogArea.SPELL), any())).thenReturn(frost);

        service.autocomplete("1", CatalogArea.SPELL, "");
        service.autocomplete("2", CatalogArea.SPELL, "");
        service.forget("1");
        service.autocomplete("1", CatalogArea.SPELL, "");
        service.autocomplete("2", CatalogArea.SPELL, "");

        verify(browseQuery, times(3)).browse(eq(CatalogArea.SPELL), any());
    }

    @Test
    void autocompleteCacheExpiresAfterTwoMinutes() {
        CatalogBrowseResult frost = browseResult(List.of(resolved("Frost", "frost")));
        when(browseQuery.browse(eq(CatalogArea.SPELL), any())).thenReturn(frost);

        service.autocomplete("1", CatalogArea.SPELL, "");
        ticker.advance(Duration.ofMinutes(3));
        service.autocomplete("1", CatalogArea.SPELL, "");

        verify(browseQuery, times(2)).browse(eq(CatalogArea.SPELL), any());
    }

    private static ResolvedEntry resolved(final String name, final String slug) {
        CatalogEntry entry = mock(CatalogEntry.class);
        org.mockito.Mockito.lenient().when(entry.name()).thenReturn(name);
        return new ResolvedEntry(entry, slug);
    }

    private static CatalogBrowseResult browseResult(final List<ResolvedEntry> entries) {
        return new CatalogBrowseResult(CatalogArea.SPELL, null, entries, entries.size(), List.of(), java.util.Map.of(),
                new CatalogFilterCriteria(null, Set.of(), java.util.Map.of(), null, null, null, Set.of()));
    }

    /** Manually advanced cache ticker. */
    private static final class AtomicLongTicker {
        private final java.util.concurrent.atomic.AtomicLong nanos = new java.util.concurrent.atomic.AtomicLong();

        long read() {
            return nanos.get();
        }

        void advance(final Duration duration) {
            nanos.addAndGet(duration.toNanos());
        }
    }

}
