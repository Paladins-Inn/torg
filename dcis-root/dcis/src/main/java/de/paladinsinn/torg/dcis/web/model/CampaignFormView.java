/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The page of the campaign for {@code ORGA} and {@code ADMIN} (ADR-062).
 *
 * @param frame    the layout data.
 * @param slug     the slug, shown only.
 * @param modified the time of the last change.
 * @param input    the values of the form.
 * @param heroes   the choice of the factions of the heroes.
 * @param villains the choice of the factions of the villains.
 * @param errors   the localized errors.
 * @param repeats  whether the reader may let the DCIS send the campaign and its data objects again ({@code ADMIN}).
 */
public record CampaignFormView(Frame frame, String slug, String modified, CampaignFormInput input, List<Option> heroes,
                               List<Option> villains, List<String> errors, boolean repeats) {
}
