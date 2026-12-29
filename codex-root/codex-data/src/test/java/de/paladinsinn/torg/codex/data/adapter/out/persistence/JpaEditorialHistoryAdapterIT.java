/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.application.port.in.EditorialHistoryQuery.Kind;
import de.paladinsinn.torg.codex.application.port.out.EditorialHistoryPort.RecordedChange;
import de.paladinsinn.torg.codex.data.CodexDataPersistenceTestSupport;
import de.paladinsinn.torg.codex.data.model.Cosm;
import de.paladinsinn.torg.codex.data.model.DifficultyNumber;
import de.paladinsinn.torg.codex.data.model.Faction;
import de.paladinsinn.torg.codex.data.model.Item;
import de.paladinsinn.torg.codex.data.model.Miracle;
import de.paladinsinn.torg.codex.data.model.MiracleList;
import de.paladinsinn.torg.codex.data.model.Perk;
import de.paladinsinn.torg.codex.data.model.PerkGroup;
import de.paladinsinn.torg.codex.data.model.Power;
import de.paladinsinn.torg.codex.data.model.PowerList;
import de.paladinsinn.torg.codex.data.model.Publication;
import de.paladinsinn.torg.codex.data.model.Race;
import de.paladinsinn.torg.codex.data.model.Shard;
import de.paladinsinn.torg.codex.data.model.Spell;
import de.paladinsinn.torg.codex.data.model.SpellList;
import de.paladinsinn.torg.codex.data.model.Tag;
import de.paladinsinn.torg.codex.data.model.Threat;
import de.paladinsinn.torg.codex.data.model.TorgEntity;
import de.paladinsinn.torg.codex.data.model.Vehicle;
import de.paladinsinn.torg.codex.data.model.VehicleWeapon;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * The change log of every editable category against PostgreSQL (ADR-066): Hibernate Envers stores each kind of field, and the
 * adapter gives both states as domain records. The rows are synthetic and removed afterwards.
 */
class JpaEditorialHistoryAdapterIT extends CodexDataPersistenceTestSupport {
    /** Longer than an entry of a PostgreSQL index may be. */
    private static final String LONG = "SYN " + UUID.randomUUID().toString().repeat(400);

    @Autowired
    private JpaEditorialHistoryAdapter history;
    @Autowired
    private TransactionTemplate transactions;
    @Autowired
    private JdbcTemplate jdbc;
    @PersistenceContext
    private EntityManager entities;
    private final List<Object> stored = new ArrayList<>();

    @AfterEach
    void removeEntries() {
        transactions.executeWithoutResult(status -> stored.forEach(entity -> entities.remove(entities.merge(entity))));
    }

    private static <T extends TorgEntity> T entry(final T entity, final Consumer<T> fields) {
        entity.setName("SYN before");
        fields.accept(entity);
        return entity;
    }

    private static VehicleWeapon weapon(final String amount) {
        VehicleWeapon weapon = new VehicleWeapon();
        weapon.setWeaponId(new UUID(1, 1));
        weapon.setAmount(amount);
        return weapon;
    }

    private static Consumer<Object> change(final Consumer<Object> change) {
        return change;
    }

    static Stream<Arguments> categories() {
        return Stream.of(
                arguments(CatalogArea.COSM, (Supplier<Object>) () -> entry(new Cosm(), cosm -> {
                    cosm.setSlug("syn-" + UUID.randomUUID());
                    cosm.setAxioms(new LinkedHashMap<>(Map.of("magic", 8)));
                }), change(cosm -> ((Cosm) cosm).getAxioms().put("magic", 9)), "axioms"),
                arguments(CatalogArea.FACTION, (Supplier<Object>) () -> entry(new Faction(), faction -> {
                    faction.setSlug("syn-" + UUID.randomUUID());
                    faction.setCosm("core-earth");
                }), change(faction -> ((Faction) faction).setSystemName("SYN system")), "systemName"),
                arguments(CatalogArea.ITEM, (Supplier<Object>) () -> entry(new Item(), item -> { }),
                        change(item -> ((Item) item).getCosms().add("aysle")), "cosms"),
                arguments(CatalogArea.MIRACLE, (Supplier<Object>) () -> entry(new Miracle(), miracle -> { }),
                        change(miracle -> {
                            DifficultyNumber dn = new DifficultyNumber();
                            dn.setLevel("SYN");
                            ((Miracle) miracle).setDn(dn);
                        }), "dn"),
                arguments(CatalogArea.MIRACLE_LIST, (Supplier<Object>) () -> entry(new MiracleList(), list -> list
                                .setMiracles(new ArrayList<>(List.of(new UUID(2, 1), new UUID(2, 2))))),
                        change(list -> ((MiracleList) list).getMiracles().removeFirst()), "miracles"),
                arguments(CatalogArea.PERK, (Supplier<Object>) () -> entry(new Perk(), perk -> { }),
                        change(perk -> ((Perk) perk).setGroup("syn-group")), "group"),
                arguments(CatalogArea.PERK_GROUP, (Supplier<Object>) () -> entry(new PerkGroup(), group -> { }),
                        change(group -> ((PerkGroup) group).setInfos("SYN")), "infos"),
                arguments(CatalogArea.POWER, (Supplier<Object>) () -> entry(new Power(), power -> { }),
                        change(power -> ((Power) power).setLimitations("SYN")), "limitations"),
                arguments(CatalogArea.POWER_LIST, (Supplier<Object>) () -> entry(new PowerList(), list -> { }),
                        change(list -> ((PowerList) list).getUnlockingPerks().add("syn-perk")), "unlockingPerks"),
                arguments(CatalogArea.PUBLICATION, (Supplier<Object>) () -> {
                    Publication publication = new Publication();
                    publication.setId(UUID.randomUUID());
                    publication.setCodexId("syn-" + publication.getId());
                    publication.setName("SYN before");
                    return publication;
                }, change(publication -> ((Publication) publication).getProductIds().add(7)), "productIds"),
                arguments(CatalogArea.RACE, (Supplier<Object>) () -> entry(new Race(), race -> { }),
                        change(race -> ((Race) race).getAttributeLimits().put("mind", 13)), "attributeLimits"),
                arguments(CatalogArea.SHARD, (Supplier<Object>) () -> entry(new Shard(), shard -> { }),
                        change(shard -> ((Shard) shard).setPowers(LONG)), "powers"),
                arguments(CatalogArea.SPELL, (Supplier<Object>) () -> entry(new Spell(), spell -> { }),
                        change(spell -> ((Spell) spell).getRequiredSkills().put("alteration", 8)), "requiredSkills"),
                arguments(CatalogArea.SPELL_LIST, (Supplier<Object>) () -> entry(new SpellList(), list -> { }),
                        change(list -> ((SpellList) list).getProducts().add("syn-pub")), "products"),
                arguments(CatalogArea.TAG, (Supplier<Object>) () -> entry(new Tag(), tag -> { }),
                        change(tag -> ((Tag) tag).setParent(new UUID(3, 1))), "parent"),
                arguments(CatalogArea.THREAT, (Supplier<Object>) () -> entry(new Threat(), threat -> threat
                                .setEquipment(new LinkedHashSet<>(List.of("SYN b", "SYN a")))),
                        change(threat -> ((Threat) threat).getEquipment().remove("SYN b")), "equipment"),
                arguments(CatalogArea.VEHICLE, (Supplier<Object>) () -> entry(new Vehicle(), vehicle -> vehicle
                                .setWeaponry(new LinkedHashSet<>(List.of(weapon("1"), weapon("2"))))),
                        change(vehicle -> ((Vehicle) vehicle).getWeaponry().add(weapon("3"))), "weaponry"));
    }

    private UUID persist(final Object entity) {
        transactions.executeWithoutResult(status -> entities.persist(entity));
        stored.add(entity);
        return (UUID) entities.getEntityManagerFactory().getPersistenceUnitUtil().getIdentifier(entity);
    }

    private void update(final Object entity, final UUID id, final Consumer<Object> change) {
        transactions.executeWithoutResult(status -> change.accept(entities.find(entity.getClass(), id)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("categories")
    void everyCategoryKeepsItsFormerStates(final CatalogArea area, final Supplier<Object> entity,
                                           final Consumer<Object> change, final String field) {
        Object created = entity.get();
        UUID id = persist(created);

        update(created, id, change);

        var page = history.revisions(area, id, 0, 10);
        assertThat(page.total()).isEqualTo(2);
        assertThat(page.content()).extracting(revision -> revision.kind()).containsExactly(Kind.CHANGED, Kind.CREATED);
        RecordedChange changed = history.change(area, id, page.content().getFirst().revision()).orElseThrow();
        assertThat(changed.previousKnown()).isTrue();
        assertThat(changed.fields()).containsExactly(field);
        assertThat(changed.before().name()).isEqualTo("SYN before");
        assertThat(changed.after().id()).isEqualTo(id);
        assertThat(changed.after()).isNotEqualTo(changed.before());

        RecordedChange creation = history.change(area, id, page.content().getLast().revision()).orElseThrow();
        assertThat(creation.kind()).isEqualTo(Kind.CREATED);
        assertThat(creation.before()).isNull();
        assertThat(creation.after()).isEqualTo(changed.before());
        assertThat(creation.fields()).as("the fields have the names of the domain record").isSubsetOf(Stream.concat(
                Arrays.stream(creation.after().getClass().getRecordComponents()).map(component -> component.getName()),
                Stream.of("deleted", "slugSeed")).collect(Collectors.toSet()));
        assertThat(history.change(area, id, -1)).isEmpty();
    }

    @Test
    void aLongDescriptionOfAnAbilityChanges() {
        Threat threat = entry(new Threat(), created -> created.getRawSpecialAbilities().put("SYN ability", LONG));
        UUID id = persist(threat);

        update(threat, id, stored -> ((Threat) stored).getRawSpecialAbilities().put("SYN ability", LONG + "x"));

        var changed = history.change(CatalogArea.THREAT, id, history.revisions(CatalogArea.THREAT, id, 0, 1).content()
                .getFirst().revision()).orElseThrow();
        assertThat(((de.paladinsinn.torg.codex.domain.model.Threat) changed.before()).specialAbilities())
                .containsExactly(Map.entry("SYN ability", LONG));
        assertThat(((de.paladinsinn.torg.codex.domain.model.Threat) changed.after()).specialAbilities())
                .containsExactly(Map.entry("SYN ability", LONG + "x"));
    }

    @Test
    void theOrderOfThePlainListsStays() {
        List<String> perks = List.of("SYN c", "SYN a", "SYN b");
        UUID id = persist(entry(new Threat(), created -> created.setPerks(new LinkedHashSet<>(perks))));

        assertThat(List.copyOf(transactions.execute(status -> entities.find(Threat.class, id).getPerks())))
                .isEqualTo(perks);
        assertThat(List.copyOf(transactions.execute(status -> entities.createQuery("SELECT t FROM Threat t WHERE t.id = :id",
                Threat.class).setParameter("id", id).getSingleResult().getPerks()))).isEqualTo(perks);
    }

    @Test
    void aDataLoadIsNoChangeAndDoesNotBlameTheNextEditor() {
        Spell spell = entry(new Spell(), created -> { });
        UUID id = persist(spell);
        jdbc.update("UPDATE torg_spell SET range = 'SYN load' WHERE id = ?", id);

        update(spell, id, stored -> ((Spell) stored).setText("SYN editor"));

        var changed = history.change(CatalogArea.SPELL, id, history.revisions(CatalogArea.SPELL, id, 0, 1).content()
                .getFirst().revision()).orElseThrow();
        assertThat(changed.fields()).isEqualTo(Set.of("text"));
    }
}
