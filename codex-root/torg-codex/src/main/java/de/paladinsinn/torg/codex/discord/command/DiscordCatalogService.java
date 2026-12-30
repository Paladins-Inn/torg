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
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.discord.card.DiscordCard;
import de.paladinsinn.torg.codex.discord.card.DiscordCardMapper;
import de.paladinsinn.torg.core.security.discord.DiscordMessages.Choice;
import de.paladinsinn.torg.core.security.discord.DiscordMessages.Embed;
import de.paladinsinn.torg.codex.discord.security.DiscordSecurityScope;
import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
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
public class DiscordCatalogService {

    /** Discord accepts at most 25 autocomplete choices. */
    static final int MAX_CHOICES = 25;
    private static final int MAX_CHOICE_LENGTH = 100;
    private static final Duration AUTOCOMPLETE_CACHE_TTL = Duration.ofMinutes(2);
    /** Most autocomplete results the cache keeps. */
    private static final int AUTOCOMPLETE_CACHE_SIZE = 10_000;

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
    // Explicit constructor: the autocomplete cache is built from the ticker parameter, which is no field.
    public DiscordCatalogService(final CatalogBrowseQuery browseQuery, final DiscordCardMapper cardMapper,
                                 final DiscordSessionRegistry sessions,
                                 final TransactionOperations readOnlyTransaction, final Ticker ticker) {
        this.browseQuery = browseQuery;
        this.cardMapper = cardMapper;
        this.sessions = sessions;
        this.readOnlyTransaction = readOnlyTransaction;
        this.autocompleteEntries = Caffeine.newBuilder()
                .expireAfterWrite(AUTOCOMPLETE_CACHE_TTL)
                .maximumSize(AUTOCOMPLETE_CACHE_SIZE)
                .ticker(ticker)
                .build();
        // A suspended registration must not leave the entries of its owned content behind (ADR-038, ADR-064).
        sessions.addSuspensionListener(this::forget);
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
        CatalogFilterCriteria criteria = criteria(search, cosm);
        return asUser(discordUserId, () -> cardMapper.toList(area, browseQuery.browse(area, criteria).entries()));
    }

    /**
     * Lists the readable members of one list or group of a list area, for example the spells of a spell list.
     *
     * <p>The list is looked up like its detail page in the web reader, so the request counts one view of the list.
     * The members are then read by the id of the list, which stays unambiguous even when two lists share a slug.</p>
     *
     * @param discordUserId requesting Discord user
     * @param area          list area, that is an area with a {@link CatalogArea#memberArea()}
     * @param subarea       slug or id of the list
     * @param cosm          optional cosm slug filter
     * @param search        optional name filter
     * @return the member list embed, a teaser when the requester does not own the list, or a hint for an unknown list
     * @throws IllegalArgumentException when {@code area} has no member area
     */
    public Embed list(final String discordUserId, final CatalogArea area, final String subarea, final String cosm,
                      final String search) {
        CatalogFilterCriteria criteria = criteria(search, cosm);
        return asUser(discordUserId, () -> {
            CatalogDetailResult detail = browseQuery.findDetail(area, subarea);
            return switch (detail) {
                case CatalogDetailResult.GrantedProductEntry granted ->
                        members(area, granted.entry(), granted.canonicalSlug(), criteria);
                case CatalogDetailResult.PublicReferenceEntry reference ->
                        members(area, reference.entry(), reference.canonicalSlug(), criteria);
                case CatalogDetailResult.Absent ignored -> cardMapper.toUnknownList(area);
                default -> cardMapper.toCard(detail).front().getFirst();
            };
        });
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
        // Checks the registration before the cache: a suspended registration drops the cached entries of the user
        // here, outside the computation of the cache.
        sessions.find(discordUserId);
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

    private Embed members(final CatalogArea area, final CatalogEntry list, final String listSlug,
                          final CatalogFilterCriteria criteria) {
        return browseQuery.browseMembers(area, list.id().toString(), criteria)
                .map(result -> cardMapper.toMemberList(area, list.name(), listSlug, result.area(), result.entries()))
                .orElseGet(() -> cardMapper.toUnknownList(area));
    }

    private static CatalogFilterCriteria criteria(final String search, final String cosm) {
        return new CatalogFilterCriteria(search, cosm == null ? Set.of() : Set.of(cosm),
                Map.of(), "name", CatalogFilterCriteria.SortDirection.ASC, null, Set.of());
    }

    private <T> T asUser(final String discordUserId, final java.util.function.Supplier<T> work) {
        return DiscordSecurityScope.callAs(sessions.find(discordUserId),
                () -> readOnlyTransaction.execute(status -> work.get()));
    }

    private static String shorten(final String name) {
        return name.length() <= MAX_CHOICE_LENGTH ? name : name.substring(0, MAX_CHOICE_LENGTH - 1) + "…";
    }
}
