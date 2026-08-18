/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import java.util.UUID;

public record VehicleWeapon(UUID weaponId, String ammo, String amount) {
}
