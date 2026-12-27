/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

/**
 * An entry of the faction navigation of the banner (ADR-065): a link to the main page of a faction.
 *
 * @param slug    the slug of the faction, for example {@code delphi-council}.
 * @param label   the name of the faction in the language of the page.
 * @param href    the main page of the faction.
 * @param current whether the page is the main page of this faction; the link then carries {@code aria-current}.
 */
public record FactionLink(String slug, String label, String href, boolean current) {
}
