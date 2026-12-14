/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * An entry of a select box or a preserved form parameter.
 *
 * @param value    the value.
 * @param label    the displayed text.
 * @param selected whether the entry is selected.
 */
public record Option(String value, String label, boolean selected) {
}
