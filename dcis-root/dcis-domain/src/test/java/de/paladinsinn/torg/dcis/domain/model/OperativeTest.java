/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-12T10:15:30Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);
    private static final UUID OWNER = UUID.fromString("90000000-0000-4000-8000-000000000001");

    @Test
    void newOperativeBelongsToTheOwnerWithDefaults() {
        Operative operative = Operative.newFor(OWNER, CLOCK);

        assertThat(operative.getId()).isNotNull();
        assertThat(operative.getOwner()).isEqualTo(OWNER);
        assertThat(operative.getCreated()).isEqualTo(NOW);
        assertThat(operative.getModified()).isEqualTo(NOW);
        assertThat(operative.getDeleted()).isNull();
        assertThat(operative.getCosm()).isEqualTo(Operative.CORE_EARTH);
        assertThat(operative.getFaction()).isEqualTo(Operative.DEFAULT_FACTION);
        assertThat(operative.getOccupation()).isNull();
        assertThat(operative.getPortraitUrl()).isNull();
        assertThat(operative.getXp()).isZero();
        assertThat(operative.getMoney()).isZero();
        assertThat(operative.getClearance()).isEqualTo(ClearanceLevel.ALPHA);
        assertThat(operative.isRetired()).isFalse();
    }

    @Test
    void defaultsAreSlugs() {
        assertThat(Operative.CORE_EARTH).isEqualTo("core-earth");
        assertThat(Operative.DEFAULT_FACTION).isEqualTo("delphi-council");
    }

    @Test
    void newOperativeBelongsToTheGivenFaction() {
        Operative operative = Operative.newFor("other-faction", OWNER, CLOCK);

        assertThat(operative.getFaction()).isEqualTo("other-faction");
        assertThat(operative.getOwner()).isEqualTo(OWNER);
    }

    @Test
    void pseudonymizingRemovesPersonalDataAndRetires() {
        UUID id = UUID.randomUUID();
        Operative original = Operative.builder()
                .id(id).faction("other-faction").owner(OWNER).ownerName("Synthetic Handler").name("Quin")
                .cosm("aysle").occupation("Pilot").portraitUrl("/images/" + UUID.randomUUID())
                .description("Secret").notes("internal").xp(120).money(400)
                .modified(NOW.minusDays(3))
                .build();

        Operative pseudonym = original.pseudonymize(CLOCK);

        assertThat(pseudonym.getOwner()).as("the operative belongs to the organisation").isNull();
        assertThat(pseudonym.getOwnerName()).isNull();
        assertThat(pseudonym.isOwnedBy(OWNER)).isFalse();
        assertThat(original.isOwnedBy(OWNER)).isTrue();
        assertThat(original.isOwnedBy(UUID.randomUUID())).isFalse();
        assertThat(original.isOwnedBy(null)).isFalse();
        assertThat(pseudonym.isOwnedBy(null)).as("nobody owns an operative of the organisation").isFalse();
        assertThat(pseudonym.getName()).isEqualTo("pseudonym-" + id.toString().replace("-", ""));
        assertThat(new OperativeNamingPolicy().violationsOf(pseudonym)).isEmpty();
        assertThat(pseudonym.getDescription()).isNull();
        assertThat(pseudonym.getPortraitUrl()).isNull();
        assertThat(pseudonym.getDeleted()).isEqualTo(NOW);
        assertThat(pseudonym.getModified()).isEqualTo(NOW);
        assertThat(pseudonym.getFaction()).isEqualTo("other-faction");
        assertThat(pseudonym.getCosm()).isEqualTo("aysle");
        assertThat(pseudonym.getOccupation()).isEqualTo("Pilot");
        assertThat(pseudonym.getNotes()).isEqualTo("internal");
        assertThat(pseudonym.getXp()).isEqualTo(120);
        assertThat(pseudonym.getMoney()).isEqualTo(400);
    }

    @Test
    void pseudonymizingKeepsAnExistingRetirementTime() {
        OffsetDateTime earlier = NOW.minusDays(5);
        Operative retired = Operative.builder().id(UUID.randomUUID()).deleted(earlier).build();

        assertThat(retired.pseudonymize(CLOCK).getDeleted()).isEqualTo(earlier);
    }

    @Test
    void clearanceFollowsTheXp() {
        assertThat(Operative.builder().xp(499).build().getClearance()).isEqualTo(ClearanceLevel.GAMMA);
        assertThat(Operative.builder().xp(1000).build().getClearance()).isEqualTo(ClearanceLevel.OMEGA);
    }

    @Test
    void retiringReturnsARetiredCopy() {
        Operative active = Operative.newFor(OWNER, Clock.offset(CLOCK, java.time.Duration.ofDays(-1)));

        Operative retired = active.retire(CLOCK);

        assertThat(retired.isRetired()).isTrue();
        assertThat(retired.getDeleted()).isEqualTo(NOW);
        assertThat(retired.getModified()).isEqualTo(NOW);
        assertThat(retired).isEqualTo(active);
        assertThat(active.isRetired()).isFalse();
    }

    @Test
    void reactivatingReturnsAnActiveCopyWithTheSameData() {
        Operative retired = Operative.newFor(OWNER, Clock.offset(CLOCK, java.time.Duration.ofDays(-2)))
                .toBuilder().name("Quin").xp(120).notes("internal").build()
                .retire(Clock.offset(CLOCK, java.time.Duration.ofDays(-1)));

        Operative active = retired.reactivate(CLOCK);

        assertThat(active.isRetired()).isFalse();
        assertThat(active.getDeleted()).isNull();
        assertThat(active.getModified()).isEqualTo(NOW);
        assertThat(active).isEqualTo(retired);
        assertThat(active.getOwner()).isEqualTo(OWNER);
        assertThat(active.getName()).isEqualTo("Quin");
        assertThat(active.getXp()).isEqualTo(120);
        assertThat(active.getNotes()).isEqualTo("internal");
        assertThat(active.getCreated()).isEqualTo(retired.getCreated());
        assertThat(retired.isRetired()).as("the original stays retired").isTrue();
    }

    @Test
    void onlyAPseudonymizedOperativeIsPseudonymized() {
        UUID id = UUID.randomUUID();
        Operative owned = Operative.builder().id(id).owner(OWNER).name("Quin").build();
        String pseudonym = "pseudonym-" + id.toString().replace("-", "");

        assertThat(owned.pseudonymize(CLOCK).isPseudonymized()).isTrue();
        assertThat(owned.isPseudonymized()).isFalse();
        assertThat(owned.retire(CLOCK).isPseudonymized()).isFalse();
        assertThat(owned.toBuilder().name(pseudonym).build().isPseudonymized())
                .as("an operative with an owner is no pseudonym, whatever its name").isFalse();
        assertThat(owned.toBuilder().owner(null).build().isPseudonymized())
                .as("an operative of the organisation with a name of its own").isFalse();
        assertThat(owned.toBuilder().owner(null).name("pseudonym-" + UUID.randomUUID().toString().replace("-", ""))
                .build().isPseudonymized()).as("the pseudonym of another operative").isFalse();
        assertThat(Operative.builder().name(pseudonym).build().isPseudonymized()).as("no id").isFalse();
    }

    @Test
    void onlyAPseudonymizedRetiredOperativeIsFrozen() {
        Operative owned = Operative.builder().id(UUID.randomUUID()).owner(OWNER).name("Quin").build();
        Operative pseudonymized = owned.pseudonymize(CLOCK);

        assertThat(pseudonymized.isFrozen()).isTrue();
        assertThat(owned.isFrozen()).isFalse();
        assertThat(owned.retire(CLOCK).isFrozen()).as("retired, but not pseudonymized").isFalse();

        Operative reactivated = pseudonymized.reactivate(CLOCK);
        assertThat(reactivated.isFrozen()).as("reactivated: a normal operative again").isFalse();
        assertThat(reactivated.isPseudonymized()).as("keeps pseudonym and stays without owner").isTrue();
        assertThat(reactivated.getOwner()).isNull();
        assertThat(reactivated.retire(CLOCK).isFrozen()).as("retired again").isTrue();
    }

    @Test
    void equalityIsBasedOnTheId() {
        UUID id = UUID.randomUUID();

        assertThat(Operative.builder().id(id).name("Alpha").build())
                .isEqualTo(Operative.builder().id(id).name("Beta").build())
                .hasSameHashCodeAs(Operative.builder().id(id).build())
                .isNotEqualTo(Operative.builder().id(UUID.randomUUID()).name("Alpha").build());
        assertThat(Operative.builder().id(id).name("Alpha").notes("secret").build().toString())
                .contains("Alpha")
                .doesNotContain("secret");
    }
}
