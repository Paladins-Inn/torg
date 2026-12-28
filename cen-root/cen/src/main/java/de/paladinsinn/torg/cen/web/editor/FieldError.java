/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

/**
 * An error of the editing page (ADR-065). The error summary links to the field, and the field shows the same text.
 *
 * @param field the id of the field.
 * @param text  the text in the language of the page.
 */
public record FieldError(String field, String text) {
    /** The id of the title. */
    public static final String TITLE = "f-title";
    /** The id of the teaser. */
    public static final String TEASER = "f-teaser";
    /** The id of the text. */
    public static final String TEXT_ID = "f-text";
    /** The id of the alternative text of the title image. */
    public static final String TITLE_IMAGE_ALT = "f-title-image-alt";
    /** The id of the first choice of the title image. */
    public static final String TITLE_IMAGE = "f-title-image-none";
    /** The id of the image field for a new image. */
    public static final String NEW_IMAGE = "f-new-image";
    /** The id of the file input for a new image. */
    public static final String NEW_IMAGE_FILE = NEW_IMAGE + "-file";
    /** The id of the URL input for a new image. */
    public static final String NEW_IMAGE_URL = NEW_IMAGE + "-url";
    /** The id of the input of a Torg Codex link. */
    public static final String CODEX_URL = "f-codex-url";
    /** The id of the main landmark, for an error of the whole article. */
    public static final String PAGE = "cen-article-state";
}
