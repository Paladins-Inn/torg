/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * The paging of a list.
 *
 * @param page        the current page, starting at 1.
 * @param pages       the number of pages, at least 1.
 * @param total       the number of found entries.
 * @param previousUrl the URL of the previous page; {@code null} on the first page.
 * @param nextUrl     the URL of the next page; {@code null} on the last page.
 */
public record Paging(int page, int pages, long total, String previousUrl, String nextUrl) {
}
