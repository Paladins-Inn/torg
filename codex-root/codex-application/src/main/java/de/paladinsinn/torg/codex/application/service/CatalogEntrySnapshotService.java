/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogEntrySnapshotQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery.EditorialDetail;
import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.EditorialCatalogWritePort;
import de.paladinsinn.torg.codex.domain.access.AccessDecision;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.access.PublicEntry;
import de.paladinsinn.torg.codex.domain.access.PublicItem;
import de.paladinsinn.torg.codex.domain.access.PublicMiracle;
import de.paladinsinn.torg.codex.domain.access.PublicMiracleList;
import de.paladinsinn.torg.codex.domain.access.PublicPerk;
import de.paladinsinn.torg.codex.domain.access.PublicPerkGroup;
import de.paladinsinn.torg.codex.domain.access.PublicPower;
import de.paladinsinn.torg.codex.domain.access.PublicPowerList;
import de.paladinsinn.torg.codex.domain.access.PublicPublication;
import de.paladinsinn.torg.codex.domain.access.PublicRace;
import de.paladinsinn.torg.codex.domain.access.PublicShard;
import de.paladinsinn.torg.codex.domain.access.PublicSpell;
import de.paladinsinn.torg.codex.domain.access.PublicSpellList;
import de.paladinsinn.torg.codex.domain.access.PublicTag;
import de.paladinsinn.torg.codex.domain.access.PublicTeaser;
import de.paladinsinn.torg.codex.domain.access.PublicThreat;
import de.paladinsinn.torg.codex.domain.access.PublicVehicle;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.Miracle;
import de.paladinsinn.torg.codex.domain.model.MiracleList;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.PerkGroup;
import de.paladinsinn.torg.codex.domain.model.Power;
import de.paladinsinn.torg.codex.domain.model.PowerList;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Race;
import de.paladinsinn.torg.codex.domain.model.Shard;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.SpellList;
import de.paladinsinn.torg.codex.domain.model.Tag;
import de.paladinsinn.torg.codex.domain.model.Threat;
import de.paladinsinn.torg.codex.domain.model.Vehicle;
import de.paladinsinn.torg.codex.domain.model.VehicleWeapon;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Reads the public state of the catalog entries for other systems (ADR-003, ADR-019). The queries that it gets see the
 * complete entries; every answer passes an allow-list record of {@code domain.access}, which decides for an anonymous
 * reader. A list names a member only if an anonymous reader may read the member, and a vehicle names only the weapons
 * whose item that reader may read.
 */
@RequiredArgsConstructor
public class CatalogEntrySnapshotService implements CatalogEntrySnapshotQuery {
    private static final int PAGE = 100;
    private static final List<CatalogArea> AREAS = List.of(CatalogArea.PUBLICATION, CatalogArea.TAG, CatalogArea.RACE,
            CatalogArea.PERK_GROUP, CatalogArea.PERK, CatalogArea.SPELL, CatalogArea.SPELL_LIST, CatalogArea.MIRACLE,
            CatalogArea.MIRACLE_LIST, CatalogArea.POWER, CatalogArea.POWER_LIST, CatalogArea.ITEM, CatalogArea.VEHICLE,
            CatalogArea.SHARD, CatalogArea.THREAT);
    /** The queries of the product-bound areas; they find every entry. */
    @NonNull
    private final Map<CatalogArea, RestrictedCatalogQuery<? extends ProductBoundEntry>> entries;
    /** The batched reads of the areas whose entries others refer to: spells, miracles, powers, and items. */
    @NonNull
    private final Map<CatalogArea, Function<List<UUID>, List<? extends ProductBoundEntry>>> referenced;
    @NonNull
    private final CatalogQuery<Publication> publications;
    @NonNull
    private final CatalogQuery<Tag> tags;
    @NonNull
    private final EditorialCatalogWritePort revisions;
    @NonNull
    private final CatalogAccessPolicy policy;

    @Override
    public List<CatalogArea> areas() {
        return AREAS;
    }

    @Override
    public Optional<Snapshot> find(final CatalogArea area, final UUID id) {
        return entry(area, id).flatMap(this::lastStateOf).flatMap(state -> revisions.revision(area, id).stream()
                .mapToObj(revision -> new Snapshot(state, revision)).findFirst());
    }

    @Override
    public Optional<PublicEntry> lastStateOf(final CatalogEntry entry) {
        Objects.requireNonNull(entry, "entry");
        PublicEntry state = switch (entry) {
            case Race race -> PublicRace.of(race, policy).orElse(null);
            case Perk perk -> PublicPerk.of(perk, policy).orElse(null);
            case PerkGroup group -> PublicPerkGroup.of(group, policy).orElse(null);
            case Spell spell -> PublicSpell.of(spell, policy).orElse(null);
            case SpellList list -> PublicSpellList.of(list, policy, granted(CatalogArea.SPELL, list.spells()))
                    .orElse(null);
            case Miracle miracle -> PublicMiracle.of(miracle, policy).orElse(null);
            case MiracleList list -> PublicMiracleList.of(list, policy,
                    granted(CatalogArea.MIRACLE, list.miracles())).orElse(null);
            case Power power -> PublicPower.of(power, policy).orElse(null);
            case PowerList list -> PublicPowerList.of(list, policy, granted(CatalogArea.POWER, list.powers()))
                    .orElse(null);
            case Item item -> PublicItem.of(item, policy).orElse(null);
            case Vehicle vehicle -> PublicVehicle.of(vehicle, policy, granted(CatalogArea.ITEM, weapons(vehicle)))
                    .orElse(null);
            case Shard shard -> PublicShard.of(shard, policy).orElse(null);
            case Threat threat -> PublicThreat.of(threat, policy).orElse(null);
            case Publication publication -> PublicPublication.of(publication);
            case Tag tag -> PublicTag.of(tag);
            // The factions and the cosms belong to CatalogSnapshotQuery.
            default -> null;
        };
        return Optional.ofNullable(state);
    }

    @Override
    public Optional<PublicTeaser> teaserOf(final CatalogArea area, final UUID id) {
        return entry(area, id).filter(ProductBoundEntry.class::isInstance).map(ProductBoundEntry.class::cast)
                .flatMap(entry -> PublicTeaser.of(entry, area.eventName(), policy, this::publication));
    }

    @Override
    public List<UUID> ids(final CatalogArea area) {
        if (area == CatalogArea.PUBLICATION) {
            return sorted(publications.peekAll(), Publication::name, Publication::id);
        }
        if (area == CatalogArea.TAG) {
            return sorted(tags.peekAll(), Tag::name, Tag::id);
        }
        RestrictedCatalogQuery<? extends ProductBoundEntry> query = query(area);
        if (query == null) {
            return List.of();
        }
        List<UUID> ids = new ArrayList<>();
        Integer offset = 0;
        while (offset != null) {
            var page = query.editorialSearch(null, offset, PAGE);
            page.items().stream().map(RestrictedCatalogQuery.EditorialSummary::id).forEach(ids::add);
            offset = page.nextOffset();
        }
        return ids;
    }

    private Optional<? extends CatalogEntry> entry(final CatalogArea area, final UUID id) {
        if (area == CatalogArea.PUBLICATION) {
            return publications.findById(id);
        }
        if (area == CatalogArea.TAG) {
            return tags.findById(id);
        }
        RestrictedCatalogQuery<? extends ProductBoundEntry> query = query(area);
        return query == null ? Optional.empty() : query.editorialDetail(id).map(EditorialDetail::source);
    }

    private RestrictedCatalogQuery<? extends ProductBoundEntry> query(final CatalogArea area) {
        return AREAS.contains(area) ? entries.get(area) : null;
    }

    private Optional<Publication> publication(final String codexId) {
        return publications.peekAll().stream().filter(publication -> codexId.equals(publication.codexId()))
                .findFirst();
    }

    private static List<UUID> weapons(final Vehicle vehicle) {
        return vehicle.weaponry() == null ? List.of() : vehicle.weaponry().stream().filter(Objects::nonNull)
                .map(VehicleWeapon::weaponId).filter(Objects::nonNull).toList();
    }

    /** The referenced entries that an anonymous reader may read. */
    private Predicate<UUID> granted(final CatalogArea area, final Collection<UUID> ids) {
        List<UUID> requested = ids == null ? List.of() : ids.stream().filter(Objects::nonNull).distinct().toList();
        Function<List<UUID>, List<? extends ProductBoundEntry>> read = referenced.get(area);
        if (requested.isEmpty() || read == null) {
            return id -> false;
        }
        Set<UUID> granted = read.apply(requested).stream()
                .filter(entry -> policy.decide(entry, OwnedProducts.anonymous()) == AccessDecision.GRANTED)
                .map(ProductBoundEntry::id).collect(Collectors.toUnmodifiableSet());
        return granted::contains;
    }

    private static <T> List<UUID> sorted(final List<T> found, final Function<T, String> name,
                                         final Function<T, UUID> id) {
        return found.stream().sorted(Comparator.comparing(name, Comparator.nullsLast(String::compareTo))
                .thenComparing(id)).map(id).toList();
    }
}
