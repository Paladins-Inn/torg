/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import de.paladinsinn.torg.core.security.Fixtures;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * The extensions of the role policy (ADR-056, ADR-064) with the rules of the DCIS: self-service, resignation, the
 * grants that never apply to the own profile, managers, key viewers, restore roles, the base role, public profiles,
 * and the visibilities of the history (ADR-053).
 */
class RolePolicyRulesTest {
    private final RolePolicy dcis = Fixtures.dcisPolicy(true);
    private final RolePolicy codex = Fixtures.policy();

    @Test
    void theOwnerSetsTheSelfServiceRolesAndResignsTheResignableOnes() {
        Set<String> handler = Set.of(Fixtures.HANDLER);
        assertThat(dcis.mayGrant(handler, Fixtures.COMMANDER, true)).isTrue();
        assertThat(dcis.mayRevoke(handler, Fixtures.HANDLER, true)).isTrue();
        assertThat(dcis.mayGrant(handler, Fixtures.COMMANDER, false)).as("not on another profile").isFalse();
        assertThat(dcis.mayGrant(handler, Fixtures.JUDGE, true)).as("nobody appoints oneself").isFalse();
        assertThat(dcis.mayRevoke(Set.of(Fixtures.JUDGE), Fixtures.JUDGE, true)).as("resignation").isTrue();
        assertThat(dcis.mayRevoke(Set.of(Fixtures.JUDGE), Fixtures.JUDGE, false)).isFalse();
        assertThat(dcis.mayRevoke(handler, "unknown", true)).isFalse();
        assertThat(dcis.mayGrant(null, Fixtures.HANDLER, true)).isFalse();
        assertThat(dcis.mayGrant(handler, "unknown", true)).isFalse();
        assertThat(dcis.isResignable(Fixtures.ORGA)).isTrue();
        assertThat(dcis.isResignable(Fixtures.ADMIN)).isFalse();
    }

    @Test
    void theOrgaAppointsJudgesOnlyOnOtherProfilesAndTheAdminEverywhere() {
        Set<String> orga = Set.of(Fixtures.ORGA);
        assertThat(dcis.mayGrant(orga, Fixtures.JUDGE, false)).isTrue();
        assertThat(dcis.mayGrant(orga, Fixtures.JUDGE, true)).isFalse();
        assertThat(dcis.mayRevoke(orga, Fixtures.JUDGE, true)).as("only as resignation").isTrue();
        assertThat(dcis.mayRevoke(orga, Fixtures.ADMIN, true)).isFalse();
        assertThat(dcis.mayGrant(Arrays.asList(null, Fixtures.ADMIN), Fixtures.JUDGE, true)).isTrue();
        assertThat(dcis.changeableFixedRoles(orga, true)).containsExactly(Fixtures.COMMANDER, Fixtures.HANDLER);
        assertThat(dcis.changeableFixedRoles(orga, false)).containsExactly(Fixtures.JUDGE);
        assertThat(dcis.changeableFixedRoles(Set.of(Fixtures.JUDGE), false)).as("managers grant nothing").isEmpty();
    }

    @Test
    void withoutRulesThePolicyBehavesAsBefore() {
        Set<String> chief = Set.of(Fixtures.CHIEF);
        assertThat(codex.rules()).isEqualTo(RolePolicy.Rules.NONE);
        assertThat(codex.mayGrant(chief, Fixtures.EDITOR_A, true)).isEqualTo(codex.mayChange(chief, Fixtures.EDITOR_A));
        assertThat(codex.mayRevoke(chief, Fixtures.CHIEF, true)).isFalse();
        assertThat(codex.changeableFixedRoles(Set.of(Fixtures.ADMIN), true))
                .isEqualTo(codex.changeableFixedRoles(Set.of(Fixtures.ADMIN)));
        assertThat(codex.isManager(Set.of(Fixtures.ADMIN))).isFalse();
        assertThat(codex.readsAllHistory(Set.of(Fixtures.ADMIN))).as("the admin reads every entry").isTrue();
        assertThat(codex.readsAllHistory(chief)).isFalse();
        assertThat(codex.manualHistoryVisibilities(Set.of(Fixtures.ADMIN))).isEmpty();
        assertThat(new RolePolicy(Fixtures.catalogue(), Map.of(), List.of(), Fixtures.ADMIN, List.of(), null)
                .rules()).isEqualTo(RolePolicy.Rules.NONE);
    }

    @Test
    void theRolesOfTheRulesAnswerTheirQuestions() {
        Set<String> judge = Set.of(Fixtures.JUDGE);
        assertThat(dcis.isManager(judge)).isTrue();
        assertThat(dcis.isKeyViewer(judge)).isTrue();
        assertThat(dcis.isRestorer(judge)).isTrue();
        assertThat(dcis.isManager(Set.of(Fixtures.ORGA))).isFalse();
        assertThat(dcis.isManager(null)).isFalse();
        assertThat(dcis.isKeyViewer(Arrays.asList(null, Fixtures.HANDLER))).isFalse();
        assertThat(dcis.readsAllHistory(Set.of(Fixtures.ORGA))).isTrue();
        assertThat(dcis.readsAllHistory(Set.of(Fixtures.HANDLER))).isFalse();
        assertThat(dcis.manualHistoryVisibilities(Set.of(Fixtures.HANDLER, Fixtures.ORGA)))
                .containsExactlyInAnyOrder(HistoryVisibility.values());
        assertThat(dcis.manualHistoryVisibilities(Arrays.asList(null, Fixtures.COMMANDER))).isEmpty();
        assertThat(dcis.manualHistoryVisibilities(null)).isEmpty();
        assertThat(dcis.rules().baseRole()).isEqualTo(Fixtures.HANDLER);
        assertThat(dcis.rules().publicProfiles()).isTrue();
        assertThat(dcis.rules().ownerRestores()).isTrue();
    }

    @Test
    void theRulesCopyTheirSetsAndDropABlankBaseRole() {
        Map<String, Set<HistoryVisibility>> manual = new HashMap<>();
        manual.put(Fixtures.HANDLER, null);
        manual.put(Fixtures.JUDGE, EnumSet.noneOf(HistoryVisibility.class));
        manual.put(Fixtures.ADMIN, EnumSet.of(HistoryVisibility.SECRET));
        RolePolicy.Rules rules = RolePolicy.Rules.builder().baseRole("  ").manualHistory(manual).build();
        assertThat(rules.baseRole()).isNull();
        assertThat(rules.selfService()).isEmpty();
        assertThat(rules.manualHistory()).containsEntry(Fixtures.HANDLER, Set.of())
                .containsEntry(Fixtures.JUDGE, Set.of()).containsEntry(Fixtures.ADMIN, Set.of(HistoryVisibility.SECRET));
        assertThat(RolePolicy.Rules.builder().baseRole(Fixtures.HANDLER).build().baseRole())
                .isEqualTo(Fixtures.HANDLER);
    }

    @Test
    void theRulesNameOnlyRolesOfTheCatalogueAndAFixedBaseRole() {
        RoleCatalogue catalogue = Fixtures.catalogue();
        assertThatIllegalArgumentException().isThrownBy(() -> policyWith(catalogue,
                RolePolicy.Rules.builder().selfService(Set.of("unknown")).build()));
        assertThatIllegalArgumentException().isThrownBy(() -> policyWith(catalogue,
                RolePolicy.Rules.builder().manualHistory(Map.of("unknown", Set.of())).build()));
        assertThatIllegalArgumentException().isThrownBy(() -> policyWith(catalogue,
                RolePolicy.Rules.builder().baseRole(Fixtures.EDITOR_A).build()))
                .withMessageContaining("base role");
        assertThatIllegalArgumentException().isThrownBy(() -> policyWith(catalogue,
                RolePolicy.Rules.builder().baseRole("nobody").build()));
        assertThat(policyWith(catalogue, RolePolicy.Rules.builder().baseRole(Fixtures.CHIEF).build()).rules()
                .baseRole()).isEqualTo(Fixtures.CHIEF);
    }

    private static RolePolicy policyWith(final RoleCatalogue catalogue, final RolePolicy.Rules rules) {
        return new RolePolicy(catalogue, Map.of(), List.of(), Fixtures.ADMIN, List.of(), rules);
    }
}
