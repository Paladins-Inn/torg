/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.UserProfileDetailDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfilePageDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.UserProfileWriteDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The mapping of the user profiles to the DTOs of the REST API (ADR-056): the caller decides which fields are present.
 * All data is synthetic.
 */
class UserProfileApiMapperTest {
    private static final String ISSUER = "https://sso.test.invalid/realms/syn";
    private static final OffsetDateTime CREATED = OffsetDateTime.parse("2026-12-21T10:00:00Z");
    private static final OffsetDateTime DELETED = OffsetDateTime.parse("2026-12-21T12:00:00Z");

    private final UserProfileApiMapper mapper = new UserProfileApiMapperImpl();

    private final UserProfile profile = UserProfile.builder()
            .id(UUID.randomUUID()).version(3).issuer(ISSUER).subject("sub-syn-owner").userName("syn-owner")
            .name("SYN Owner").email("syn-owner@example.invalid").discordId("syn#0001").publiclyVisible(true)
            .roles(Set.of(UserRole.ADMIN, UserRole.COMMANDER, UserRole.HANDLER)).blacklist(Set.of())
            .created(CREATED).modified(CREATED).build();
    private final UserProfile blocked = UserProfile.builder()
            .id(UUID.randomUUID()).version(0).issuer(ISSUER).subject("sub-syn-blocked").userName("syn-blocked")
            .name("SYN Blocked").created(CREATED).modified(CREATED).deleted(DELETED).build();

    private static OperativeCaller caller(final String subject, final String... roles) {
        return new OperativeCaller("syn-caller", Set.of(roles), ISSUER, subject, null);
    }

    @Test
    void theRolesAreListedInTheOrderOfTheEnum() {
        UserProfileSummaryDto summary = mapper.toSummary(profile);

        assertThat(summary.roles()).containsExactly("HANDLER", "COMMANDER", "ADMIN");
        assertThat(summary.deleted()).isFalse();
        assertThat(summary.deletedAt()).isNull();
        assertThat(mapper.toSummary(blocked).deleted()).isTrue();
        assertThat(mapper.toSummary(blocked).deletedAt()).isEqualTo(DELETED);
    }

    @Test
    void aPageKeepsItsPagingData() {
        UserProfilePageDto page = mapper.toPage(new Page<>(List.of(profile, blocked), 1, 2, 5));

        assertThat(page.content()).extracting(UserProfileSummaryDto::name).containsExactly("SYN Owner", "SYN Blocked");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.totalPages()).isEqualTo(3);
    }

    @Test
    void theOwnerSeesTheContactDataButNotTheIdentity() {
        UserProfileDetailDto detail = mapper.toDetail(profile,
                List.of(new BlacklistEntry(blocked.getId(), "SYN Blocked"), new BlacklistEntry(UUID.randomUUID(), null)),
                caller("sub-syn-owner", "HANDLER"));

        assertThat(detail.email()).isEqualTo("syn-owner@example.invalid");
        assertThat(detail.discordId()).isEqualTo("syn#0001");
        assertThat(detail.issuer()).isNull();
        assertThat(detail.subject()).isNull();
        assertThat(detail.blacklist()).hasSize(2).first().satisfies(entry -> {
            assertThat(entry.id()).isEqualTo(blocked.getId());
            assertThat(entry.name()).isEqualTo("SYN Blocked");
        });
        assertThat(detail.blacklist().get(1).name()).isNull();
        assertThat(detail.version()).isEqualTo(3);
        assertThat(detail.userName()).isEqualTo("syn-owner");
        assertThat(detail.created()).isEqualTo(CREATED);
    }

    @Test
    void anAdminSeesEverythingAndOthersSeeNeitherContactNorIdentity() {
        UserProfileDetailDto admin = mapper.toDetail(profile, List.of(), caller("sub-syn-admin", "ADMIN"));
        UserProfileDetailDto judge = mapper.toDetail(profile, List.of(), caller("sub-syn-judge", "JUDGE"));
        UserProfileDetailDto stranger = mapper.toDetail(profile, null, OperativeCaller.anonymous());

        assertThat(admin.email()).isEqualTo("syn-owner@example.invalid");
        assertThat(admin.issuer()).isEqualTo(ISSUER);
        assertThat(admin.subject()).isEqualTo("sub-syn-owner");
        assertThat(judge.email()).isNull();
        assertThat(judge.discordId()).isNull();
        assertThat(judge.issuer()).isNull();
        assertThat(judge.blacklist()).isEmpty();
        assertThat(stranger.email()).isNull();
        assertThat(stranger.subject()).isNull();
        assertThat(stranger.blacklist()).isNull();
    }

    @Test
    void theChangesTakeAMissingVisibilityAsNotPublicAndAMissingBlacklistAsEmpty() {
        UUID other = UUID.randomUUID();
        UserProfileChanges full = mapper.toChanges(new UserProfileWriteDto(4, "SYN Name", true, List.of(other), List.of("syn-alpha"), "x"));
        UserProfileChanges sparse = mapper.toChanges(new UserProfileWriteDto(null, "SYN Name", null, null, null, null));

        assertThat(full).isEqualTo(new UserProfileChanges(4, "SYN Name", true, Set.of(other)));
        assertThat(sparse).isEqualTo(new UserProfileChanges(null, "SYN Name", false, Set.of()));
    }

    @Test
    void roleNamesAreReadCaseInsensitivelyAndUnknownNamesAreRejected() {
        assertThat(mapper.toRoles(null)).isNull();
        assertThat(mapper.toRoles(List.of("handler", "JUDGE"))).containsExactly(UserRole.HANDLER, UserRole.JUDGE);
        assertThat(mapper.toRoleFilter(null)).isNull();
        assertThat(mapper.toRoleFilter(" ")).isNull();
        assertThat(mapper.toRoleFilter("commander")).isEqualTo(UserRole.COMMANDER);
        assertThatThrownBy(() -> mapper.toRole("player")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("player");
        assertThatThrownBy(() -> mapper.toRoles(Arrays.asList("HANDLER", null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theDetailListsTheCommanderFactionsSorted() {
        UserProfile commander = profile.toBuilder().commanderFactions(Set.of("syn-beta", "syn-alpha")).build();

        UserProfileDetailDto detail = mapper.toDetail(commander, null, caller("sub-syn-owner", "HANDLER"));

        assertThat(detail.commanderFactions()).containsExactly("syn-alpha", "syn-beta");
        assertThat(mapper.toDetail(profile, null, caller("sub-syn-owner", "HANDLER")).commanderFactions()).isEmpty();
    }
}
