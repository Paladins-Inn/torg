/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

/**
 * One image of the image form of a faction (ADR-042, ADR-043): upload, URL, removal, and alternative text, with a
 * preview of the stored image.
 *
 * @param kind      the slug of the image: {@code logo}, {@code favicon}, or {@code symbol}; the prefix of the input names.
 * @param legend    the localized name of the image.
 * @param hint      the localized hint: use, type, and size.
 * @param url       the URL in the URL input: the submitted one, else the source URL of an imported image.
 * @param src       the preview of the stored image; {@code null} for none.
 * @param alt       the alternative text in its input.
 * @param accept    the media types of the file input.
 * @param error     the localized error of the image; {@code null} for none.
 * @param altError  the localized error of the alternative text; {@code null} for none.
 */
public record FactionImageField(String kind, String legend, String hint, String url, String src, String alt,
                                String accept, String error, String altError) {
}
