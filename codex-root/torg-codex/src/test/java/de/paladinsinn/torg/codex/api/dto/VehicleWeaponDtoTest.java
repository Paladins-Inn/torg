/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.dto;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The weapon mount of a vehicle as the REST API returns it. The free-tier data has no vehicle weapons, so the mapper
 * tests never build one.
 */
class VehicleWeaponDtoTest {

    @Test
    void keepsWeaponAmmunitionAndAmount() {
        UUID weapon = UUID.fromString("3f1c2a52-6a0e-4a31-9d4b-0f3c6a1d2e7b");

        VehicleWeaponDto mount = new VehicleWeaponDto(weapon, "AP rounds", "2");

        assertThat(mount.weaponId()).isEqualTo(weapon);
        assertThat(mount.ammo()).isEqualTo("AP rounds");
        assertThat(mount.amount()).isEqualTo("2");
        assertThat(mount).isEqualTo(new VehicleWeaponDto(weapon, "AP rounds", "2"));
    }
}
