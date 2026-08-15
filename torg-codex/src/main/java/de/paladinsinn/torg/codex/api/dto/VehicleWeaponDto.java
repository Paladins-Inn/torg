/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.dto;

import java.util.UUID;

/** DTO for a weapon mount on a vehicle. */
public record VehicleWeaponDto(UUID weaponId, String ammo, String amount) {}

