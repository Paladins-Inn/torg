/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * The participation restrictions of a gaming session (ADR-056, ADR-060): inactive profiles, blacklists in both
 * directions, the arbitration-blocklist, and the handler blocks of a briefing.
 */
class ParticipationRestrictionPolicyTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-30T10:00:00Z");
    private static final UUID HANDLER = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID COMMANDER = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID OTHER = UUID.fromString("00000000-0000-4000-8000-000000000003");
    private static final UUID ARBITRATION = UUID.fromString("00000000-0000-4000-8000-000000000004");

    private final ParticipationRestrictionPolicy policy = new ParticipationRestrictionPolicy();

    @Test
    void anOperativeWithoutOwnerJoinsAlways() {
        assertThat(policy.mayJoin(null, Map.of(), List.of(COMMANDER), Set.of(), true)).isTrue();
    }

    @Test
    void anActiveHandlerWithoutRestrictionJoins() {
        Map<UUID, UserProfile> profiles = profiles(active(HANDLER), active(COMMANDER), active(OTHER));

        assertThat(policy.mayJoin(HANDLER, profiles, Arrays.asList(COMMANDER, OTHER, null, HANDLER), Set.of(), false))
                .isTrue();
    }

    @Test
    void aBlockedMissingLockedOrClosedHandlerStaysOut() {
        Map<UUID, UserProfile> profiles = profiles(active(HANDLER), active(COMMANDER));
        assertThat(policy.mayJoin(HANDLER, profiles, List.of(COMMANDER), Set.of(), true)).as("blocked").isFalse();
        assertThat(policy.mayJoin(HANDLER, profiles(active(COMMANDER)), List.of(COMMANDER), Set.of(), false))
                .as("missing").isFalse();
        assertThat(policy.mayJoin(HANDLER, profiles(active(HANDLER).toBuilder().locked(NOW).build()),
                List.of(), Set.of(), false)).as("locked").isFalse();
        assertThat(policy.mayJoin(HANDLER, profiles(active(HANDLER).toBuilder().deleted(NOW).build()),
                List.of(), Set.of(), false)).as("closed").isFalse();
    }

    @Test
    void aBlacklistInEitherDirectionKeepsTheHandlerOut() {
        assertThat(policy.mayJoin(HANDLER, profiles(blacklisting(HANDLER, COMMANDER), active(COMMANDER)),
                List.of(COMMANDER), Set.of(), false)).isFalse();
        assertThat(policy.mayJoin(HANDLER, profiles(active(HANDLER), blacklisting(COMMANDER, HANDLER)),
                List.of(COMMANDER), Set.of(), false)).isFalse();
        assertThat(policy.mayJoin(HANDLER, profiles(active(HANDLER)), List.of(OTHER), Set.of(), false))
                .as("a participant without a known profile has no blacklist").isTrue();
    }

    @Test
    void theArbitrationBlocklistKeepsTheHandlerOut() {
        Map<UUID, UserProfile> profiles = profiles(active(HANDLER), active(OTHER));

        assertThat(policy.mayJoin(HANDLER, profiles, List.of(OTHER),
                Set.of(ArbitrationBlock.of(OTHER, HANDLER, ARBITRATION)), false)).isFalse();
        assertThat(policy.mayJoin(HANDLER, profiles, List.of(OTHER),
                Set.of(ArbitrationBlock.of(OTHER, COMMANDER, ARBITRATION)), false)).isTrue();
    }

    @Test
    void participantsShareASessionWithoutRestrictions() {
        Map<UUID, UserProfile> profiles = profiles(active(HANDLER), active(COMMANDER), active(OTHER));

        assertThat(policy.mayShare(Arrays.asList(COMMANDER, HANDLER, OTHER, HANDLER, null), profiles, Set.of(),
                Set.of())).isTrue();
        assertThat(policy.mayShare(List.of(), Map.of(), Set.of(), Set.of())).isTrue();
    }

    @Test
    void anyRestrictionAmongTheParticipantsForbidsTheSession() {
        Map<UUID, UserProfile> profiles = profiles(active(HANDLER), active(COMMANDER), active(OTHER));
        List<UUID> members = List.of(COMMANDER, HANDLER, OTHER);

        assertThat(policy.mayShare(members, profiles, Set.of(), Set.of(OTHER))).as("blocked handler").isFalse();
        assertThat(policy.mayShare(members, profiles(active(HANDLER), active(COMMANDER)), Set.of(), Set.of()))
                .as("missing profile").isFalse();
        assertThat(policy.mayShare(members, profiles(active(HANDLER), active(COMMANDER),
                active(OTHER).toBuilder().locked(NOW).build()), Set.of(), Set.of())).as("locked").isFalse();
        assertThat(policy.mayShare(members, profiles(active(HANDLER), active(COMMANDER), blacklisting(OTHER, HANDLER)),
                Set.of(), Set.of())).as("blacklist").isFalse();
        assertThat(policy.mayShare(members, profiles, Set.of(ArbitrationBlock.of(HANDLER, OTHER, ARBITRATION)),
                Set.of())).as("arbitration-blocklist").isFalse();
    }

    @Test
    void aHandlerBlockNeedsItsBriefingTheHandlerAndTheTime() {
        UUID briefing = UUID.randomUUID();
        BriefingHandlerBlock block = new BriefingHandlerBlock(briefing, HANDLER, null, NOW);

        assertThat(block.blockedBy()).isNull();
        assertThatNullPointerException().isThrownBy(() -> new BriefingHandlerBlock(null, HANDLER, COMMANDER, NOW));
        assertThatNullPointerException().isThrownBy(() -> new BriefingHandlerBlock(briefing, null, COMMANDER, NOW));
        assertThatNullPointerException().isThrownBy(() -> new BriefingHandlerBlock(briefing, HANDLER, COMMANDER,
                null));
    }

    private static UserProfile active(final UUID id) {
        return UserProfile.builder().id(id).roles(Set.of(UserRole.HANDLER)).blacklist(Set.of()).build();
    }

    private static UserProfile blacklisting(final UUID id, final UUID blocked) {
        return active(id).toBuilder().blacklist(Set.of(blocked)).build();
    }

    private static Map<UUID, UserProfile> profiles(final UserProfile... profiles) {
        Map<UUID, UserProfile> result = new HashMap<>();
        Arrays.stream(profiles).forEach(profile -> result.put(profile.getId(), profile));
        return result;
    }
}
