/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The image form of a faction (ADR-042, ADR-043): logo, favicon, and symbol image, for {@code ORGA} and {@code ADMIN}.
 *
 * @param frame        the layout data.
 * @param name         the display name of the faction.
 * @param action       the target of the form.
 * @param cancelUrl    the detail page of the faction.
 * @param fields       the three images.
 * @param historyEntry the text of the history entry.
 * @param errors       the localized errors of the form, also those of the fields.
 * @param urlImport    whether the images may be given as URL of another website: the shared image import is
 *                     enabled ({@code torg.images.remote-import.enabled}).
 */
public record FactionImagesFormView(Frame frame, String name, String action, String cancelUrl,
                                    List<FactionImageField> fields, String historyEntry, List<String> errors,
                                    boolean urlImport) {
}
