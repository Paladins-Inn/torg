/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

/**
 * An entry of the news ticker (ADR-065): only the kind and the name of a source object that is public in the DCIS.
 *
 * @param kind the kind in the language of the page, for example {@code Mission}.
 * @param name the name of the source object.
 */
public record TickerEntry(String kind, String name) {
}
