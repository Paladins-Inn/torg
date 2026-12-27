/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.ui;

import de.paladinsinn.torg.core.test.ui.Persona;

import java.util.Arrays;

/**
 * The personas of the Torg Codex UI tests (ADR-058): synthetic users with invented subjects and user names.
 *
 * <p>Each persona that signs in carries its role groups in the claim {@code groups}, at the full paths below the parent
 * group {@code torg-codex} that the Torg Codex maps to its editorial roles (ADR-025, ADR-056, ADR-064), for example
 * {@code /torg-codex/editors/<codex-id>}.</p>
 */
public final class CodexPersonas {
    /** The parent group of the roles of the Torg Codex ({@code kp.sso.role-group-parent}). */
    private static final String PARENT = "/torg-codex/";

    /** The visitor who does not sign in. */
    public static final Persona ANONYMOUS = Persona.anonymous();

    private CodexPersonas() {
    }

    /**
     * @param subject  the subject and the base of the user name; editorial suites start it with their suite name, so
     *                 that their clean-up finds the records the persona created.
     * @param codexIds the Codex IDs of the publications the persona edits.
     * @return an editor of the publications, with the group {@code /torg-codex/editors/<codex-id>} for each of them.
     */
    public static Persona editor(final String subject, final String... codexIds) {
        return new Persona(subject, "syn-ui-" + subject, "SYN-UI-" + subject,
                Arrays.stream(codexIds).map(id -> PARENT + "editors/" + id).toList());
    }
}
