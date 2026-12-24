/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

/**
 * The acting user of a use case of the system information (ADR-059).
 *
 * @param name  the display name of the user. The system information stores it as the author of a message: on creation
 *              the creator, on every change the last editor. The application passes a name that people recognise,
 *              not an opaque identifier; a blank name stores no author.
 * @param admin whether the caller holds the admin authority that the application configures
 *              ({@code torg.system-information.admin-authority}).
 */
public record SystemInformationCaller(String name, boolean admin) {
}
