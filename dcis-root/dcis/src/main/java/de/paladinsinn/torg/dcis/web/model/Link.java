/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * A link with a visible text.
 *
 * @param url   the target.
 * @param label the visible text.
 */
public record Link(String url, String label) {
}
