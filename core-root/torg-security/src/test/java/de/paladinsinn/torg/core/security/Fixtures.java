/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security;

import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RolePolicy;

import java.util.Base64;
import java.util.List;
import java.util.Map;

/** Synthetic configuration of the tests: the role catalogue and the role policy of the Torg Codex. */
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
}
