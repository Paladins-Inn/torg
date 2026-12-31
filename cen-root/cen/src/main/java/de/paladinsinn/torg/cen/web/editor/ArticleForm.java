/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleField;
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
 * @param language      the language of the variant.
 * @param title         the title.
 * @param teaser        the teaser (Markdown).
 * @param text          the text (Markdown).
 * @param titleImage    the title image, or {@code null} for none.
 * @param titleImageAlt the alternative text of the title image in the language of the variant.
 * @param framings      the framings that the form sent, by image; without JavaScript there are none.
 * @param aiAssisted    whether the form holds the output of an AI service, which the saved variant then records
 *                      (ADR-071).
 */
public record ArticleForm(String language, String title, String teaser, String text, UUID titleImage,
                          String titleImageAlt, Map<UUID, ImageFraming> framings, boolean aiAssisted) {
    /** The prefix of the names of the framing inputs of an image, followed by its id. */
    static final String FRAMING = "framing-";
    /** The name of the hidden input that marks AI output in the form. */
    static final String AI_ASSISTED = "aiAssisted";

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

    /**
     * A form without AI output.
     *
     * @param language      the language of the variant.
     * @param title         the title.
     * @param teaser        the teaser.
     * @param text          the text.
     * @param titleImage    the title image, or {@code null}.
     * @param titleImageAlt the alternative text of the title image.
     * @param framings      the framings by image.
     */
    public ArticleForm(final String language, final String title, final String teaser, final String text,
                       final UUID titleImage, final String titleImageAlt, final Map<UUID, ImageFraming> framings) {
        this(language, title, teaser, text, titleImage, titleImageAlt, framings, false);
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
        return new ArticleForm(language, parameter.apply("title"),
                parameter.apply("teaser"), parameter.apply("text"), uuid(parameter.apply("titleImage")),
                parameter.apply("titleImageAlt"), framings, "true".equals(parameter.apply(AI_ASSISTED)));
    }

    /**
     * @param article  the article.
     * @param language the language of the variant.
     * @return the stored content; an empty text for a language without a variant.
     */
    static ArticleForm of(final Article article, final String language) {
        ArticleVariant variant = stored(article, language);
        return new ArticleForm(language, variant.title(), variant.teaser(), variant.text(),
                article.titleImage(), variant.titleImageAlt(), Map.of());
    }

    private static ArticleVariant stored(final Article article, final String language) {
        return article.variants().getOrDefault(language, new ArticleVariant(language, "", "", ""));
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
        return new ArticleVariant(language, title, teaser, text, titleImageAlt, aiAssisted);
    }

    /**
     * @param proposal the English variant that an AI service wrote.
     * @return the form with its title, teaser, and text, marked as AI output; the title image stays.
     */
    ArticleForm withProposal(final ArticleVariant proposal) {
        return new ArticleForm(language, proposal.title(), proposal.teaser(), proposal.text(), titleImage,
                titleImageAlt, framings, true);
    }

    /**
     * @param field the field.
     * @return the text of the field in the form.
     */
    String field(final ArticleField field) {
        return variant().field(field);
    }

    /**
     * @param article the stored article.
     * @return whether the text and the title image of the form are the stored ones, so nothing is unsaved.
     */
    boolean matches(final Article article) {
        ArticleVariant stored = stored(article, language);
        return hasTextOf(stored) && stored.titleImageAlt().equals(titleImageAlt)
                && Objects.equals(article.titleImage(), titleImage) && (!aiAssisted || stored.aiAssisted());
    }

    /**
     * @param stored a stored variant.
     * @return whether the form has its title, teaser, and text.
     */
    boolean hasTextOf(final ArticleVariant stored) {
        return stored.title().strip().equals(title) && stored.teaser().equals(teaser) && stored.text().equals(text);
    }

    /**
     * @return the form without the text of its language, with the title image and the framings of the article.
     */
    ArticleForm withoutText() {
        return new ArticleForm(language, "", "", "", titleImage, "", framings, false);
    }

    /**
     * @param article the stored article.
     * @return the form without a title image that the article does not have any more.
     */
    ArticleForm rebased(final Article article) {
        boolean kept = titleImage == null || article.images().contains(titleImage);
        Map<UUID, ImageFraming> left = new LinkedHashMap<>(framings);
        left.keySet().retainAll(article.images());
        return new ArticleForm(language, title, teaser, text, kept ? titleImage : null,
                kept ? titleImageAlt : "", left, aiAssisted);
    }
}
