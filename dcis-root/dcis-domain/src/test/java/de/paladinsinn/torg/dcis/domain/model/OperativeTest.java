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
import java.util.List;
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

        assertThat(pseudonym.getOwner()).as("the operative stays assigned to its player").isEqualTo(OWNER);
        assertThat(pseudonym.isOwnedBy(OWNER)).isTrue();
        assertThat(original.isOwnedBy(OWNER)).isTrue();
        assertThat(original.isOwnedBy(UUID.randomUUID())).isFalse();
        assertThat(original.isOwnedBy(null)).isFalse();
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
    void thePurgeOfTheOwnerPseudonymizesTheOperativeAndRemovesTheOwner() {
        Operative owned = Operative.builder().id(UUID.randomUUID()).owner(OWNER).ownerName("Synthetic Handler")
                .name("Quin").description("Secret").build();
        Operative deletedBefore = owned.pseudonymize(Clock.offset(CLOCK, java.time.Duration.ofDays(-1)));

        for (Operative before : List.of(owned, owned.retire(CLOCK), deletedBefore, deletedBefore.reactivate(CLOCK))) {
            Operative released = before.releaseToOrganisation(CLOCK);

            assertThat(released.getOwner()).as("the operative belongs to the organisation").isNull();
            assertThat(released.getOwnerName()).isNull();
            assertThat(released.isOwnedBy(null)).as("nobody owns an operative of the organisation").isFalse();
            assertThat(released.isFrozen()).isTrue();
            assertThat(released.getDescription()).isNull();
            assertThat(released.getName()).isEqualTo(owned.pseudonymize(CLOCK).getName());
        }
        assertThat(deletedBefore.releaseToOrganisation(CLOCK).getDeleted()).as("keeps the time of the deletion")
                .isEqualTo(deletedBefore.getDeleted());
    }

    @Test
    void onlyAnOperativeWithNothingButItsPseudonymizedDataIsPseudonymized() {
        UUID id = UUID.randomUUID();
        Operative owned = Operative.builder().id(id).owner(OWNER).name("Quin").build();
        String pseudonym = "pseudonym-" + id.toString().replace("-", "");
        Operative deleted = owned.toBuilder().description("Secret").build().pseudonymize(CLOCK);

        assertThat(deleted.isPseudonymized()).as("with its owner").isTrue();
        assertThat(deleted.releaseToOrganisation(CLOCK).isPseudonymized()).as("without an owner").isTrue();
        assertThat(owned.isPseudonymized()).isFalse();
        assertThat(owned.retire(CLOCK).isPseudonymized()).isFalse();
        assertThat(owned.toBuilder().owner(null).build().isPseudonymized())
                .as("an operative of the organisation with a name of its own").isFalse();
        assertThat(owned.toBuilder().name("pseudonym-" + UUID.randomUUID().toString().replace("-", ""))
                .build().isPseudonymized()).as("the pseudonym of another operative").isFalse();
        assertThat(deleted.toBuilder().description("New").build().isPseudonymized()).as("a description").isFalse();
        assertThat(deleted.toBuilder().portraitUrl("https://example.invalid/p.png").build().isPseudonymized())
                .as("a portrait").isFalse();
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
        assertThat(reactivated.isPseudonymized()).as("keeps its pseudonym").isTrue();
        assertThat(reactivated.getOwner()).as("stays assigned").isEqualTo(OWNER);
        assertThat(reactivated.toBuilder().description("New").build().retire(CLOCK).isFrozen())
                .as("retired with new data: can be deleted again").isFalse();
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
