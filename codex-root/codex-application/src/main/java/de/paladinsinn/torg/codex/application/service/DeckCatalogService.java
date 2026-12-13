/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.DeckArchiveFormat;
import de.paladinsinn.torg.codex.application.port.in.DeckArchivePlan;
import de.paladinsinn.torg.codex.application.port.in.DeckArchivePlan.PlannedEntry;
import de.paladinsinn.torg.codex.application.port.in.DeckCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckDownloadQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckDownloadResult;
import de.paladinsinn.torg.codex.application.port.in.PublicationDeckContribution;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.port.out.DeckAssetPort;
import de.paladinsinn.torg.codex.application.port.out.DeckPersistencePort;
import de.paladinsinn.torg.codex.application.port.out.DeckUsageObserver;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import de.paladinsinn.torg.codex.domain.catalog.DetailAccessOutcome;
import de.paladinsinn.torg.codex.domain.deck.Deck;
import de.paladinsinn.torg.codex.domain.deck.DeckAccess;
import de.paladinsinn.torg.codex.domain.deck.DeckAccessPolicy;
import de.paladinsinn.torg.codex.domain.deck.DeckArchiveLayout;
import de.paladinsinn.torg.codex.domain.deck.DeckCard;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Framework-independent implementation of the deck reading and archive-preparation use cases
 * (ADR-032). Ownership comes exclusively from {@link CallerProductsPort} -- the same single
 * mechanism {@code RestrictedCatalogQueryService} uses -- so the web layer never resolves
 * ownership itself.
 */
public final class DeckCatalogService implements DeckCatalogQuery, DeckDownloadQuery {

    private final DeckPersistencePort persistence;
    private final DeckAssetPort assets;
    private final CallerProductsPort callerProducts;
    private final DeckAccessPolicy policy;
    private final CatalogUsageObserver usageObserver;
    private final DeckUsageObserver deckUsageObserver;

    public DeckCatalogService(
            final DeckPersistencePort persistence,
            final DeckAssetPort assets,
            final CallerProductsPort callerProducts,
            final DeckAccessPolicy policy,
            final CatalogUsageObserver usageObserver) {
        this(persistence, assets, callerProducts, policy, usageObserver, (deckSlug, format) -> { });
    }

    public DeckCatalogService(
            final DeckPersistencePort persistence,
            final DeckAssetPort assets,
            final CallerProductsPort callerProducts,
            final DeckAccessPolicy policy,
            final CatalogUsageObserver usageObserver,
            final DeckUsageObserver deckUsageObserver) {
        this.persistence = Objects.requireNonNull(persistence, "persistence");
        this.assets = Objects.requireNonNull(assets, "assets");
        this.callerProducts = Objects.requireNonNull(callerProducts, "callerProducts");
        this.policy = Objects.requireNonNull(policy, "policy");
        this.usageObserver = Objects.requireNonNull(usageObserver, "usageObserver");
        this.deckUsageObserver = Objects.requireNonNull(deckUsageObserver, "deckUsageObserver");
    }

    @Override
    public List<Deck> listDecks() {
        usageObserver.categoryAccessed(CatalogArea.DECK);
        return peekDecks();
    }

    @Override
    public List<Deck> peekDecks() {
        OwnedProducts owned = callerProducts.current();
        List<Deck> granted = new ArrayList<>();
        for (Deck deck : persistence.findAll()) {
            if (policy.decide(deck, owned) instanceof DeckAccess.Granted g) {
                granted.add(g.ownedView());
            }
        }
        return List.copyOf(granted);
    }

    @Override
    public DeckAccess findByIdentifier(final String slugOrId) {
        Optional<Deck> found = resolve(slugOrId);
        if (found.isEmpty()) {
            usageObserver.detailNotFound(CatalogArea.DECK);
            return new DeckAccess.Absent();
        }
        OwnedProducts owned = callerProducts.current();
        DeckAccess access = policy.decide(found.get(), owned);
        switch (access) {
            case DeckAccess.Granted g ->
                    usageObserver.detailAccessed(CatalogArea.DECK, g.ownedView().slug(), DetailAccessOutcome.DRM_GRANTED);
            case DeckAccess.Teaser t ->
                    usageObserver.detailAccessed(CatalogArea.DECK, t.deck().slug(), DetailAccessOutcome.TEASER);
            case DeckAccess.Absent ignored -> usageObserver.detailNotFound(CatalogArea.DECK);
        }
        return access;
    }

    @Override
    public List<PublicationDeckContribution> contributionsOf(final String publicationCodexId) {
        List<PublicationDeckContribution> contributions = new ArrayList<>();
        for (Deck deck : persistence.findAll()) {
            long count = deck.cards().stream()
                    .filter(card -> publicationCodexId.equals(card.publicationCodexId()))
                    .count();
            if (count > 0) {
                contributions.add(new PublicationDeckContribution(deck.slug(), deck.name(), deck.type(), (int) count));
            }
        }
        return List.copyOf(contributions);
    }

    @Override
    public DeckDownloadResult prepare(final String slugOrId, final DeckArchiveFormat format) {
        Optional<Deck> found = resolve(slugOrId);
        if (found.isEmpty()) {
            return new DeckDownloadResult.Absent();
        }
        OwnedProducts owned = callerProducts.current();
        return switch (policy.decide(found.get(), owned)) {
            case DeckAccess.Absent ignored -> new DeckDownloadResult.Absent();
            case DeckAccess.Teaser t -> new DeckDownloadResult.Denied(t.requiredProducts());
            case DeckAccess.Granted g -> {
                DeckArchivePlan plan = buildPlan(g.ownedView(), format);
                deckUsageObserver.downloadServed(g.ownedView().slug(), format);
                yield new DeckDownloadResult.Ready(plan);
            }
        };
    }

    private Optional<Deck> resolve(final String slugOrId) {
        Optional<UUID> parsed = CatalogSlugs.tryParseUuid(slugOrId);
        if (parsed.isPresent()) {
            return persistence.findById(parsed.get());
        }
        String normalized = CatalogSlugs.normalize(slugOrId);
        if (normalized.isEmpty()) {
            return Optional.empty();
        }
        return persistence.findBySlug(normalized);
    }

    private DeckArchivePlan buildPlan(final Deck owned, final DeckArchiveFormat format) {
        String extension = format.getCardExtension();
        List<PlannedEntry> entries = new ArrayList<>();
        Set<String> distinctPublications = new LinkedHashSet<>();
        for (DeckCard card : owned.cards()) {
            distinctPublications.add(card.publicationCodexId());
        }

        if (format.isSdf()) {
            for (DeckCard card : owned.cards()) {
                entries.add(plannedEntry(card, owned.slug(), extension, "images/" + card.code() + "." + extension));
            }
            String firstPublication = owned.cards().getFirst().publicationCodexId();
            entries.add(backEntry(firstPublication, owned.slug(), extension, "images/back." + extension));
            String manifest = FoundryDeckDescriptor.render(owned.name(), owned.cards(), extension);
            return new DeckArchivePlan(owned.slug(), format,
                    "torg-codex-" + owned.slug() + "-foundry-sdf.zip", entries, "deck.yaml", manifest);
        }

        for (DeckCard card : owned.cards()) {
            entries.add(plannedEntry(card, owned.slug(), extension, owned.slug() + "/" + card.code() + "." + extension));
        }
        for (String publication : distinctPublications) {
            entries.add(backEntry(publication, owned.slug(), extension,
                    owned.slug() + "/back-" + publication + "." + extension));
        }
        String readme = buildReadme(owned, distinctPublications);
        String suffix = format == DeckArchiveFormat.CARDS_WEBP ? "webp" : "jpg";
        return new DeckArchivePlan(owned.slug(), format,
                "torg-codex-" + owned.slug() + "-" + suffix + ".zip", entries, "README.txt", readme);
    }

    private PlannedEntry plannedEntry(
            final DeckCard card, final String deckSlug, final String extension, final String entryName) {
        String fileName = DeckArchiveLayout.cardAssetFileName(card, extension);
        String classpathPath = DeckArchiveLayout.classpathAssetPath(card.publicationCodexId(), deckSlug, fileName);
        requireAsset(classpathPath, deckSlug, card.code());
        return new PlannedEntry(entryName, classpathPath);
    }

    private PlannedEntry backEntry(
            final String publicationCodexId, final String deckSlug, final String extension, final String entryName) {
        String fileName = DeckArchiveLayout.backAssetFileName(extension);
        String classpathPath = DeckArchiveLayout.classpathAssetPath(publicationCodexId, deckSlug, fileName);
        requireAsset(classpathPath, deckSlug, "back");
        return new PlannedEntry(entryName, classpathPath);
    }

    private void requireAsset(final String classpathPath, final String deckSlug, final String code) {
        if (!assets.exists(classpathPath)) {
            throw new IllegalStateException(
                    "Missing deck asset: deck=" + deckSlug + " code=" + code + " path=" + classpathPath);
        }
    }

    private String buildReadme(final Deck deck, final Set<String> publications) {
        return "Torg Codex - " + deck.name() + "\n"
                + "Cards included: " + deck.cardCount() + "\n"
                + "Source publications: " + String.join(", ", publications) + "\n"
                + "Downloaded from https://torg-codex.com/decks for the publications you own.\n";
    }
}
