/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.image;

/**
 * The acting user of an image use case.
 *
 * @param name       the user name (owner of uploaded images)
 * @param privileged whether the caller holds a privileged role (ORGA/ADMIN) and may delete foreign images
 */
public record ImageCaller(String name, boolean privileged) {
}
