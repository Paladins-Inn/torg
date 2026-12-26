/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.BlacklistedProfileDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileBlacklistDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileCommanderFactionsDto;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The mapping of the blacklist and the commander factions of a user profile to the DTOs of the DCIS sub-resources
 * (ADR-014, ADR-056, ADR-064). All data is synthetic.
 */
class UserProfileExtensionApiMapperTest {
    private static final UUID ID = UUID.fromString("90000000-0000-4000-8000-0000000000e1");
    private static final UUID BOB = UUID.fromString("90000000-0000-4000-8000-0000000000e2");

    private final UserProfileExtensionApiMapper mapper = new UserProfileExtensionApiMapperImpl();

    @Test
    void theBlacklistKeepsTheOrderOfTheUseCaseAndTheVersionOfTheProfile() {
        UserProfile profile = UserProfile.builder().id(ID).version(3).build();

        UserProfileBlacklistDto dto = mapper.toBlacklist(profile, List.of(new BlacklistEntry(BOB, "Bob"),
                new BlacklistEntry(ID, null)));

        assertThat(dto).isEqualTo(new UserProfileBlacklistDto(3, List.of(new BlacklistedProfileDto(BOB, "Bob"),
                new BlacklistedProfileDto(ID, null))));
    }

    @Test
    void theCommanderFactionsAreSorted() {
        UserProfile profile = UserProfile.builder().id(ID).version(5).commanderFactions(Set.of("zeta", "alpha"))
                .build();

        assertThat(mapper.toCommanderFactions(profile))
                .isEqualTo(new UserProfileCommanderFactionsDto(5, List.of("alpha", "zeta")));
        assertThat(mapper.sorted(Set.of("b", "a"))).containsExactly("a", "b");
    }

    @Test
    void nothingMapsToNothing() {
        assertThat(mapper.toBlacklist(null, null)).isNull();
        assertThat(mapper.toBlacklist(null, List.of()).version()).isNull();
        assertThat(mapper.toBlacklist(UserProfile.builder().id(ID).build(), null).blacklist()).isNull();
        assertThat(mapper.toCommanderFactions(null)).isNull();
        assertThat(mapper.toBlacklisted(null)).isNull();
    }
}
