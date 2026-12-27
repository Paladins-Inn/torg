/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.core.content.image.web.ImageFramingForm;
import de.paladinsinn.torg.core.domain.image.ImageFraming;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/**
 * The content of the editing page (ADR-065): the text of one language variant, the title image, and the framings of the
 * images. Every button of the page sends the whole form, so no action loses unsaved text.
 *
 * @param version       the version of the article that the editor saw.
 * @param language      the language of the variant.
 * @param title         the title.
 * @param teaser        the teaser (Markdown).
 * @param text          the text (Markdown).
 * @param titleImage    the title image, or {@code null} for none.
 * @param titleImageAlt the alternative text of the title image in the language of the variant.
 * @param framings      the framings that the form sent, by image; without JavaScript there are none.
 */
public record ArticleForm(int version, String language, String title, String teaser, String text, UUID titleImage,
                          String titleImageAlt, Map<UUID, ImageFraming> framings) {
    /** The prefix of the names of the framing inputs of an image, followed by its id. */
    static final String FRAMING = "framing-";
    /** A version that no article has: a form without a readable version counts as outdated. */
    static final int NO_VERSION = -1;

    /**
     * Copies the framings and normalises the line ends that a browser sends.
     */
    public ArticleForm {
        title = lines(title).strip();
        teaser = lines(teaser);
        text = lines(text);
        titleImageAlt = lines(titleImageAlt).strip();
        framings = Map.copyOf(framings);
    }

    private static String lines(final String value) {
        return Objects.toString(value, "").replace("\r\n", "\n");
    }

    /**
     * Reads the form of a request.
     *
     * @param parameter the request parameters by name.
     * @param language  the language of the variant.
     * @param images    the images of the article, whose framings the form may hold.
     * @return the form.
     */
    static ArticleForm read(final Function<String, String> parameter, final String language,
                            final Collection<UUID> images) {
        Map<UUID, ImageFraming> framings = new LinkedHashMap<>();
        images.forEach(image -> ImageFramingForm.read(parameter, FRAMING + image)
                .ifPresent(framing -> framings.put(image, framing)));
        return new ArticleForm(version(parameter.apply("version")), language, parameter.apply("title"),
                parameter.apply("teaser"), parameter.apply("text"), uuid(parameter.apply("titleImage")),
                parameter.apply("titleImageAlt"), framings);
    }

    /**
     * @param article  the article.
     * @param language the language of the variant.
     * @return the stored content; an empty text for a language without a variant.
     */
    static ArticleForm of(final Article article, final String language) {
        ArticleVariant variant = stored(article, language);
        return new ArticleForm(article.version(), language, variant.title(), variant.teaser(), variant.text(),
                article.titleImage(), variant.titleImageAlt(), Map.of());
    }

    private static ArticleVariant stored(final Article article, final String language) {
        return article.variants().getOrDefault(language, new ArticleVariant(language, "", "", ""));
    }

    private static int version(final String value) {
        try {
            return Integer.parseInt(Objects.toString(value, ""));
        } catch (NumberFormatException e) {
            return NO_VERSION;
        }
    }

    /**
     * @param value a UUID from a request; may be {@code null} or malformed.
     * @return the UUID, or {@code null}.
     */
    static UUID uuid(final String value) {
        try {
            return value == null ? null : UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * @return the language variant for the use cases.
     */
    ArticleVariant variant() {
        return new ArticleVariant(language, title, teaser, text, titleImageAlt);
    }

    /**
     * @param article the stored article.
     * @return whether the text and the title image of the form are the stored ones, so nothing is unsaved.
     */
    boolean matches(final Article article) {
        ArticleVariant stored = stored(article, language);
        return hasTextOf(stored) && stored.titleImageAlt().equals(titleImageAlt)
                && Objects.equals(article.titleImage(), titleImage);
    }

    /**
     * @param stored a stored variant.
     * @return whether the form has its title, teaser, and text.
     */
    boolean hasTextOf(final ArticleVariant stored) {
        return stored.title().strip().equals(title) && stored.teaser().equals(teaser) && stored.text().equals(text);
    }

    /**
     * @param newVersion the version of the article after a command of the same request.
     * @return the form with the version.
     */
    ArticleForm withVersion(final int newVersion) {
        return new ArticleForm(newVersion, language, title, teaser, text, titleImage, titleImageAlt, framings);
    }

    /**
     * @return the form without the text of its language, with the title image and the framings of the article.
     */
    ArticleForm withoutText() {
        return new ArticleForm(version, language, "", "", "", titleImage, "", framings);
    }

    /**
     * @param article the stored article.
     * @return the form on the version of the article, without a title image that the article does not have any more.
     */
    ArticleForm rebased(final Article article) {
        boolean kept = titleImage == null || article.images().contains(titleImage);
        Map<UUID, ImageFraming> left = new LinkedHashMap<>(framings);
        left.keySet().retainAll(article.images());
        return new ArticleForm(article.version(), language, title, teaser, text, kept ? titleImage : null,
                kept ? titleImageAlt : "", left);
    }
}
