/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * A group of choices of a select box, rendered as {@code <optgroup>}.
 *
 * @param label   the translated label of the group, for example the name of a faction.
 * @param options the choices of the group.
 */
public record OptionGroup(String label, List<Option> options) {
}
