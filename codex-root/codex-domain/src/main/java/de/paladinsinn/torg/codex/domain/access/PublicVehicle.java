/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Vehicle;
import de.paladinsinn.torg.codex.domain.model.VehicleWeapon;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The part of a vehicle that may leave the Torg Codex: what an anonymous reader sees (ADR-003, ADR-019). An
 * explicit allow-list: a field of {@link Vehicle} that is not named here never leaves the Torg Codex. Every text passes the
 * censoring of the free tier.
 *
 * @param id           the stable id
 * @param slug         the base of the reader slug
 * @param name         the name
 * @param restricted   whether an anonymous reader sees only the purchase teaser; every value below is then
 *                     {@code null} because it is hidden, not because it is empty
 * @param publications the codex ids of the publications, sorted
 * @param clearance    the name of the clearance level, or {@code null} for none or if hidden
 * @param type the type of the vehicle, or {@code null} for none, if hidden, or if a condition on a product censors a
 *        part of it
 * @param cosms the cosms, sorted, or {@code null} if hidden
 * @param axiomTech the technology axiom, or {@code null} for none, if hidden, or if a condition on a product censors a
 *        part of it
 * @param unique whether the vehicle is unique, or {@code null} if hidden
 * @param speed the speed, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param speedValue the speed value, or {@code null} for none, if hidden, or if a condition on a product censors a
 *        part of it
 * @param speedMod the speed modifier, or {@code null} for none, if hidden, or if a condition on a product censors a
 *        part of it
 * @param size the size, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param passengers the passengers, or {@code null} for none, if hidden, or if a condition on a product censors a part
 *        of it
 * @param maneuverRating the maneuver rating, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 * @param wounds the wounds, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param tough the toughness, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param priceMoney the price in money, or {@code null} if hidden
 * @param priceInfluence the price in influence, or {@code null} if hidden
 * @param weaponry the weapons whose item an anonymous reader may read, in their order, or {@code null} if hidden
 * @param text the description as Markdown source, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 */
public record PublicVehicle(UUID id,
        String slug,
        String name,
        boolean restricted,
        List<String> publications,
        String clearance,
        String type,
        List<String> cosms,
        String axiomTech,
        Boolean unique,
        String speed,
        String speedValue,
        String speedMod,
        String size,
        String passengers,
        String maneuverRating,
        String wounds,
        String tough,
        Long priceMoney,
        Integer priceInfluence,
        List<PublicVehicleWeapon> weaponry,
        String text) implements PublicEntry {

    /** Copies the lists. */
    public PublicVehicle {
        publications = List.copyOf(publications);
        cosms = cosms == null ? null : List.copyOf(cosms);
        weaponry = weaponry == null ? null : List.copyOf(weaponry);
    }

    /**
     * Reduces a vehicle to its public part.
     *
     * @param vehicle the complete vehicle
     * @param policy the access rule of the readers
     * @param granted whether an anonymous reader may read a referenced entry
     * @return the public part; empty for a vehicle without publications, which no reader finds
     */
    public static Optional<PublicVehicle> of(final Vehicle vehicle, final CatalogAccessPolicy policy,
                                             final Predicate<UUID> granted) {
        return PublicEntries.restricted(vehicle, policy).map(restricted -> new PublicVehicle(
                vehicle.id(), vehicle.slug(), vehicle.name(), restricted, PublicEntries.publications(vehicle),
                PublicEntries.clearance(restricted, vehicle.clearanceLevel()),
                PublicEntries.text(restricted, vehicle.type()),
                PublicEntries.sorted(restricted, vehicle.cosms()),
                PublicEntries.text(restricted, vehicle.axiomTech()),
                PublicEntries.value(restricted, vehicle.unique()),
                PublicEntries.text(restricted, vehicle.speed()),
                PublicEntries.text(restricted, vehicle.speedValue()),
                PublicEntries.text(restricted, vehicle.speedMod()),
                PublicEntries.text(restricted, vehicle.size()),
                PublicEntries.text(restricted, vehicle.passengers()),
                PublicEntries.text(restricted, vehicle.maneuverRating()),
                PublicEntries.text(restricted, vehicle.wounds()),
                PublicEntries.text(restricted, vehicle.tough()),
                PublicEntries.value(restricted, vehicle.priceMoney()),
                PublicEntries.value(restricted, vehicle.priceInfluence()),
                weapons(restricted, vehicle.weaponry(), granted),
                PublicEntries.text(restricted, vehicle.text())));
    }

    private static List<PublicVehicleWeapon> weapons(final boolean restricted,
                                                     final List<VehicleWeapon> weapons,
                                                     final Predicate<UUID> granted) {
        if (restricted) {
            return null;
        }
        return weapons == null ? List.of() : weapons.stream().filter(Objects::nonNull)
                .filter(weapon -> weapon.weaponId() != null && granted.test(weapon.weaponId()))
                .map(weapon -> new PublicVehicleWeapon(weapon.weaponId(), PublicText.of(weapon.ammo()),
                        PublicText.of(weapon.amount())))
                .toList();
    }
}
