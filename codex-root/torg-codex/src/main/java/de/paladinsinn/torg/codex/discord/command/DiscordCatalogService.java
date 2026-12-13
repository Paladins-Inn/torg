/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.command;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.ResolvedEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.discord.card.DiscordCard;
import de.paladinsinn.torg.codex.discord.card.DiscordCardMapper;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Choice;
import de.paladinsinn.torg.codex.discord.interaction.DiscordMessages.Embed;
import de.paladinsinn.torg.codex.discord.security.DiscordSecurityScope;
import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Reads the catalog for Discord users through the driving port {@link CatalogBrowseQuery} (ADR-038).
 *
 * <p>Every read runs in a read-only transaction inside the {@link DiscordSecurityScope} of the requesting Discord
 * user, so access decisions and censoring come from the single mechanism of the core.</p>
 */
public final class DiscordCatalogService {

    /** Discord accepts at most 25 autocomplete choices. */
    static final int MAX_CHOICES = 25;
    private static final int MAX_CHOICE_LENGTH = 100;
    private static final Duration AUTOCOMPLETE_CACHE_TTL = Duration.ofMinutes(2);

    private final CatalogBrowseQuery browseQuery;
    private final DiscordCardMapper cardMapper;
    private final DiscordSessionRegistry sessions;
    private final TransactionOperations readOnlyTransaction;
    private final Cache<String, List<ResolvedEntry>> autocompleteEntries;

    /**
     * @param browseQuery         driving port of the catalog
     * @param cardMapper          card mapper
     * @param sessions            registrations of Discord users
     * @param readOnlyTransaction read-only transaction template
     * @param ticker              time source of the autocomplete cache
     */
    public DiscordCatalogService(final CatalogBrowseQuery browseQuery, final DiscordCardMapper cardMapper,
                                 final DiscordSessionRegistry sessions,
                                 final TransactionOperations readOnlyTransaction, final Ticker ticker) {
        this.browseQuery = browseQuery;
        this.cardMapper = cardMapper;
        this.sessions = sessions;
        this.readOnlyTransaction = readOnlyTransaction;
        this.autocompleteEntries = Caffeine.newBuilder()
                .expireAfterWrite(AUTOCOMPLETE_CACHE_TTL)
                .maximumSize(10_000)
                .ticker(ticker)
                .build();
    }

    /**
     * Looks up an entry and renders it as a card for the requester.
     *
     * @param discordUserId requesting Discord user
     * @param area          catalog area
     * @param slugOrId      slug or id of the entry
     * @return the card
     */
    public DiscordCard show(final String discordUserId, final CatalogArea area, final String slugOrId) {
        return asUser(discordUserId, () -> cardMapper.toCard(browseQuery.findDetail(area, slugOrId)));
    }

    /**
     * Lists the readable entries of an area.
     *
     * @param discordUserId requesting Discord user
     * @param area          catalog area
     * @param cosm          optional cosm slug filter
     * @param search        optional name filter
     * @return the list embed
     */
    public Embed list(final String discordUserId, final CatalogArea area, final String cosm, final String search) {
        CatalogFilterCriteria criteria = new CatalogFilterCriteria(search, cosm == null ? Set.of() : Set.of(cosm),
                Map.of(), "name", CatalogFilterCriteria.SortDirection.ASC, null, Set.of());
        return asUser(discordUserId, () -> cardMapper.toList(area, browseQuery.browse(area, criteria).entries()));
    }

    /**
     * Suggests entries of an area whose name contains the typed text.
     *
     * @param discordUserId requesting Discord user
     * @param area          catalog area
     * @param typed         text typed so far
     * @return at most 25 choices
     */
    public List<Choice> autocomplete(final String discordUserId, final CatalogArea area, final String typed) {
        String needle = typed == null ? "" : typed.strip().toLowerCase(Locale.ROOT);
        List<ResolvedEntry> entries = autocompleteEntries.get(discordUserId + "|" + area.slug(),
                ignored -> asUser(discordUserId, () -> browseQuery.browse(area, new CatalogFilterCriteria(
                        null, Set.of(), Map.of(), "name", CatalogFilterCriteria.SortDirection.ASC, null, Set.of()))
                        .entries()));
        return entries.stream()
                .filter(entry -> entry.entry().name().toLowerCase(Locale.ROOT).contains(needle))
                .limit(MAX_CHOICES)
                .map(entry -> new Choice(shorten(entry.entry().name()), entry.canonicalSlug()))
                .toList();
    }

    /** Drops the cached autocomplete entries of a user, e.g. after a new registration or a logout. */
    public void forget(final String discordUserId) {
        autocompleteEntries.asMap().keySet().removeIf(key -> key.startsWith(discordUserId + "|"));
    }

    private <T> T asUser(final String discordUserId, final java.util.function.Supplier<T> work) {
        return DiscordSecurityScope.callAs(sessions.find(discordUserId),
                () -> readOnlyTransaction.execute(status -> work.get()));
    }

    private static String shorten(final String name) {
        return name.length() <= MAX_CHOICE_LENGTH ? name : name.substring(0, MAX_CHOICE_LENGTH - 1) + "…";
    }
}
