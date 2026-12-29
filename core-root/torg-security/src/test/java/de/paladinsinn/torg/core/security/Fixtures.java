/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security;

import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RolePolicy;

import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Synthetic configuration of the tests: the role catalogue and the role policy of the Torg Codex, and a policy with the
 * extensions of the DCIS (ADR-056).
 */
public final class Fixtures {
    /** The fixed admin role. */
    public static final String ADMIN = "admin";
    /** The fixed chief editor role. */
    public static final String CHIEF = "chief-editor";
    /** A scoped editor role. */
    public static final String EDITOR_A = "editors/SYN-A";
    /** Another scoped editor role. */
    public static final String EDITOR_B = "editors/SYN-B";
    /** A synthetic key of the field encryption. */
    public static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    private Fixtures() {
    }

    /**
     * @return the role catalogue of the Torg Codex.
     */
    public static RoleCatalogue catalogue() {
        return new RoleCatalogue(List.of(ADMIN, CHIEF), Map.of("editors", "ROLE_EDITOR_"));
    }

    /**
     * @param listers the roles that see the lean list of the profiles.
     * @return the role policy of the Torg Codex.
     */
    public static RolePolicy policy(final String... listers) {
        return new RolePolicy(catalogue(), Map.of(ADMIN, List.of(ADMIN, CHIEF, "editors/*"), CHIEF,
                List.of("editors/*")), List.of(ADMIN), ADMIN, List.of(listers));
    }

    /**
     * @return a role policy with public profiles whose chief editor sees the lean list of every profile.
     */
    public static RolePolicy leanPublicPolicy() {
        return new RolePolicy(catalogue(), Map.of(), List.of(ADMIN), ADMIN, List.of(CHIEF),
                RolePolicy.Rules.builder().publicProfiles(true).build());
    }

    /** The DCIS base role. */
    public static final String HANDLER = "handler";
    /** The DCIS self-service role besides the handler. */
    public static final String COMMANDER = "commander";
    /** The DCIS role that appoints judges. */
    public static final String ORGA = "orga";
    /** The DCIS manager role. */
    public static final String JUDGE = "judge";

    /** Every role of the tests: the stored roles of a caller who lost no role since the sign-in (ADR-064). */
    public static final Set<String> EVERY_ROLE = Set.of(ADMIN, CHIEF, EDITOR_A, EDITOR_B, HANDLER, COMMANDER, ORGA,
            JUDGE);

    /**
     * @return the role catalogue of the DCIS.
     */
    public static RoleCatalogue dcisCatalogue() {
        return new RoleCatalogue(List.of(HANDLER, COMMANDER, ORGA, JUDGE, ADMIN), Map.of());
    }

    /**
     * @param publicProfiles whether public profiles are visible to everyone.
     * @return the role policy of the DCIS with all extensions (ADR-053, ADR-056).
     */
    public static RolePolicy dcisPolicy(final boolean publicProfiles) {
        return new RolePolicy(dcisCatalogue(), Map.of(ADMIN, List.of(HANDLER, COMMANDER, ORGA, JUDGE, ADMIN),
                ORGA, List.of(JUDGE)), List.of(ADMIN), ADMIN, List.of(), RolePolicy.Rules.builder()
                .selfService(Set.of(HANDLER, COMMANDER)).resignable(Set.of(JUDGE, ORGA)).notOnOwn(Set.of(ORGA))
                .managerRoles(Set.of(JUDGE)).keyViewerRoles(Set.of(JUDGE)).restoreRoles(Set.of(JUDGE))
                .idSearchRoles(Set.of(ORGA, JUDGE, ADMIN))
                .ownerRestores(true).baseRole(HANDLER).publicProfiles(publicProfiles)
                .historyReadAllRoles(Set.of(JUDGE, ORGA))
                .manualHistory(Map.of(ADMIN, EnumSet.allOf(HistoryVisibility.class),
                        JUDGE, EnumSet.allOf(HistoryVisibility.class),
                        ORGA, EnumSet.of(HistoryVisibility.PRIVATE, HistoryVisibility.SECRET),
                        HANDLER, EnumSet.of(HistoryVisibility.PUBLIC, HistoryVisibility.PRIVATE)))
                .build());
    }
}
