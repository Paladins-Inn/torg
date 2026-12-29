/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history.web;

/**
 * An option of a select box of a history.
 *
 * @param value    the submitted value.
 * @param label    the label.
 * @param selected whether it is selected.
 */
public record HistoryOption(String value, String label, boolean selected) {
}
