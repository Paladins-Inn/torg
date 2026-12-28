/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

/**
 * An entry of the category navigation of the banner (ADR-065): a link to the page of the articles of a kind.
 *
 * @param area    the area of the kind, for example {@code mission}.
 * @param label   the name of the category in the language of the page, for example {@code Missions}.
 * @param href    the category page, with the faction of the page.
 * @param current whether the page is this category page; the link then carries {@code aria-current}.
 */
public record CategoryLink(String area, String label, String href, boolean current) {
}
