/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import java.util.UUID;

/**
 * A weapon of a vehicle as an anonymous reader sees it (ADR-019): only weapons whose item that reader may read.
 *
 * @param weaponId the id of the item of the weapon
 * @param ammo     the ammunition, or {@code null} for none or if a condition on a product censors a part of it
 * @param amount   the amount, or {@code null} for none or if a condition on a product censors a part of it
 */
public record PublicVehicleWeapon(UUID weaponId, String ammo, String amount) {
}
