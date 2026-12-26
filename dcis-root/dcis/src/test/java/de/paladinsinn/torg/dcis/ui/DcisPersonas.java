/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RoleGroupMapping;
import de.paladinsinn.torg.core.test.ui.Persona;
import de.paladinsinn.torg.dcis.domain.model.UserRole;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * The personas of the DCIS UI tests (ADR-058): synthetic users with invented subjects and user names.
 *
 * <p>Each persona that signs in carries the one role group of its role in the claim {@code groups}, at the exact path
 * that the role groups of torg-security ({@link RoleGroupMapping}) accept with an empty
 * {@code kp.sso.role-group-parent}, for example {@code /handler}. The DCIS takes the roles of a user profile from this claim at every login (ADR-056), so
 * {@link DcisUiData} stores the same roles with the profile of each persona.</p>
 */
public final class DcisPersonas {
    /** The role groups of the DCIS as torg-security maps them, below an empty parent (ADR-056, ADR-064). */
    private static final RoleGroupMapping GROUPS = new RoleGroupMapping(new RoleCatalogue(
            Arrays.stream(UserRole.values()).map(UserRole::getGroup).toList(), Map.of()), "");

    /** The start of the subject of every persona; no row of {@code dcis-data-test} has such a subject. */
    public static final String SUBJECT_PREFIX = "syn-ui-subject-";

    /** The handler who owns the operatives of the UI data; publicly visible profile. */
    public static final Persona HANDLER_A = persona("handler-a", "Handler A", UserRole.HANDLER);
    /** The handler of one operative of the UI data; profile not publicly visible. */
    public static final Persona HANDLER_B = persona("handler-b", "Handler B", UserRole.HANDLER);
    /** The commander of the briefing and the report of the UI data. */
    public static final Persona COMMANDER = persona("commander", "Commander", UserRole.COMMANDER);
    /** The organiser of the shared campaign. */
    public static final Persona ORGA = persona("orga", "Orga", UserRole.ORGA);
    /** The arbitrator of conflicts. */
    public static final Persona JUDGE = persona("judge", "Judge", UserRole.JUDGE);
    /** The administrator. */
    public static final Persona ADMIN = persona("admin", "Admin", UserRole.ADMIN);
    /** The visitor who does not sign in. */
    public static final Persona ANONYMOUS = Persona.anonymous();

    /** The personas that sign in, in the order of their user profiles in {@link DcisUiData}. */
    static final List<Persona> SIGNED_IN = List.of(HANDLER_A, HANDLER_B, COMMANDER, ORGA, JUDGE, ADMIN);

    private DcisPersonas() {
    }

    /**
     * @param persona a persona that signs in.
     * @return the roles of the persona, read from its role groups as the DCIS reads them.
     */
    static List<UserRole> roles(final Persona persona) {
        return persona.groups().stream()
                .map(group -> UserRole.of(GROUPS.roleOf(group).orElseThrow()).orElseThrow())
                .toList();
    }

    private static Persona persona(final String id, final String displayName, final UserRole role) {
        return new Persona(SUBJECT_PREFIX + id, "syn-ui-" + id, "SYN-UI-" + displayName,
                List.of(GROUPS.groupPathOf(role.getGroup())));
    }
}
