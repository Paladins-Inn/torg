/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The form of the commander factions of a user profile (ADR-056, ADR-064).
 *
 * @param frame     the layout data.
 * @param id        the id of the profile.
 * @param name      the name of the profile.
 * @param cancelUrl the Commander factions tab of the profile.
 * @param factions  all factions, the chosen ones checked, with the target and the version of the form.
 * @param errors    the errors of the form.
 */
public record ProfileCommanderFactionsFormView(Frame frame, String id, String name, String cancelUrl,
                                               CommanderFactionsView factions, List<String> errors) {
}
