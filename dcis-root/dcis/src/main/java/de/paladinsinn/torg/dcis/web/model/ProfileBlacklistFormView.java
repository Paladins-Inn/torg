/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The form of the blacklist of a user profile (ADR-056, ADR-064).
 *
 * @param frame        the layout data.
 * @param id           the id of the profile.
 * @param name         the name of the profile.
 * @param action       the target of the form.
 * @param cancelUrl    the Blacklist tab of the profile.
 * @param shown        the profiles that were blocked when the form was opened, sent back hidden.
 * @param candidates   the profiles that may go on the blacklist, the blocked ones selected.
 * @param historyEntry the text of the history entry as entered; empty for the default text.
 * @param errors       the errors of the form.
 */
public record ProfileBlacklistFormView(Frame frame, String id, String name, String action, String cancelUrl,
                                       Set<UUID> shown, List<Option> candidates, String historyEntry,
                                       List<String> errors) {
}
