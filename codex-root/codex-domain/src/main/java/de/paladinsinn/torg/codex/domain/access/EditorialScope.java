/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.core.domain.rules.DifficultyNumber;
import de.paladinsinn.torg.codex.domain.model.Faction;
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
import de.paladinsinn.torg.codex.domain.model.Threat;
import de.paladinsinn.torg.codex.domain.model.Vehicle;
import de.paladinsinn.torg.codex.domain.model.VehicleWeapon;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;

/** Editorial access to uncensored catalog records (ADR-025), independent of reader ownership. */
public final class EditorialScope {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private EditorialScope() {
    }

    /**
     * Effective editorial authority for one operation.
     * @param chief whether the caller has catalog-wide authority
     * @param publicationIds exact registered Codex IDs with effective grants
     */
    public record Grants(boolean chief, Set<String> publicationIds) {
        public static final Grants NONE = new Grants(false, Set.of());

        public Grants {
            publicationIds = Set.copyOf(publicationIds);
        }

        public boolean allowsChange(CatalogEntry saved, CatalogEntry proposed) {
            return allows(saved) && allows(proposed);
        }

        public boolean allows(CatalogEntry entry) {
            if (entry == null) {
                return false;
            }
            if (chief) {
                return true;
            }
            if (entry instanceof Publication publication) {
                return assigned(publication.codexId());
            }
            if (!(entry instanceof ProductBoundEntry bound) || bound.products() == null
                    || bound.products().isEmpty() || !bound.products().stream().allMatch(this::assigned)
                    || !field(bound.slugSeed())) {
                return false;
            }
            return switch (bound) {
                case Cosm e -> fields(e.slug(), e.name(), e.axioms(), e.text(), e.worldLaws());
                case Faction e -> fields(e.slug(), e.name(), e.cosm(), e.systemName(), e.text());
                case Item e -> fields(e.name(), e.type(), e.cosms(), e.axiomTech(), e.axiomMagic(),
                        e.priceMoney(), e.priceInfluence(), e.bonus(), e.ammo(), e.range(), e.features(),
                        e.additionalFeatures(), e.text());
                case Miracle e -> fields(e.name(), e.axiom(), e.requiredSkills(), e.castingTime(), e.dn(),
                        e.range(), e.duration(), e.text());
                case MiracleList e -> fields(e.name(), e.cosms(), e.unlockingPerks(), e.text(), e.notes(), e.disableIf());
                case Perk e -> fields(e.name(), e.cosms(), e.group(), e.prerequisites(), e.text());
                case PerkGroup e -> fields(e.name(), e.text(), e.infos());
                case Power e -> fields(e.name(), e.axiom(), e.requiredSkills(), e.castingTime(), e.dn(),
                        e.range(), e.duration(), e.text(), e.enhancements(), e.limitations());
                case PowerList e -> fields(e.name(), e.cosms(), e.unlockingPerks(), e.text(), e.notes(), e.disableIf());
                case Race e -> fields(e.name(), e.attributeLimits(), e.abilities(), e.text(), e.perkText());
                case Shard e -> fields(e.name(), e.cosms(), e.possibilities(), e.tappingDifficulty(), e.purpose(),
                        e.text(), e.powers(), e.restrictions());
                case Spell e -> fields(e.name(), e.axiom(), e.requiredSkills(), e.castingTime(), e.dn(),
                        e.range(), e.duration(), e.text());
                case SpellList e -> fields(e.name(), e.cosms(), e.unlockingPerks(), e.text(), e.notes(), e.disableIf());
                case Threat e -> fields(e.name(), e.cosms(), e.subName(), e.quote(), e.text(), e.charisma(),
                        e.dexterity(), e.mind(), e.spirit(), e.strength(), e.skills(), e.moveWalk(), e.moveFly(),
                        e.moveSwim(), e.tough(), e.shock(), e.wounds(), e.equipment(), e.perks(), e.possibilities(),
                        e.specialAbilities());
                case Vehicle e -> fields(e.name(), e.type(), e.cosms(), e.axiomTech(), e.speed(), e.speedValue(),
                        e.speedMod(), e.size(), e.passengers(), e.maneuverRating(), e.wounds(), e.tough(),
                        e.priceMoney(), e.priceInfluence(), e.weaponry(), e.text());
                default -> false;
            };
        }

        private boolean assigned(String id) {
            return id != null && !id.isBlank() && publicationIds.contains(id);
        }

        private boolean fields(Object... values) {
            return Arrays.stream(values).allMatch(this::field);
        }

        /**
         * Whether a single field value stays inside the granted publications. Numbers carry no
         * markup and are always in scope; unknown value types are denied (fail closed).
         * Package-private so the deny-by-default branch can be tested directly.
         */
        boolean field(Object value) {
            return switch (value) {
                case null -> true;
                case Integer ignored -> true;
                case Long ignored -> true;
                case String text -> ConditionalBlockProcessor.dependencies(text)
                        .filter(publicationIds::containsAll).isPresent();
                case Map<?, ?> map -> field(map.keySet()) && field(map.values());
                case java.util.Collection<?> items -> items.stream().allMatch(this::field);
                case DifficultyNumber dn -> fields(dn.level(), dn.text());
                case VehicleWeapon weapon -> fields(weapon.ammo(), weapon.amount());
                default -> false;
            };
        }
    }
}
