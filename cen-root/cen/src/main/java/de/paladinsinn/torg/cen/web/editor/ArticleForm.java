/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleField;
import de.paladinsinn.torg.cen.domain.ArticleLanguage;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.core.content.image.web.ImageFramingForm;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * The content of the editing page (ADR-065): the text of one language variant, the title image, and the framings of the
 * images. Every button of the page sends the whole form, so no action loses unsaved text. The unsaved texts of the other
 * languages travel with the form as drafts, until the editor saves them (ADR-071).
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
 * @param drafts        the unsaved texts of the other languages by language code.
 */
public record ArticleForm(String language, String title, String teaser, String text, UUID titleImage,
                          String titleImageAlt, Map<UUID, ImageFraming> framings, boolean aiAssisted,
                          Map<String, Draft> drafts) {
    /** The prefix of the names of the framing inputs of an image, followed by its id. */
    static final String FRAMING = "framing-";
    /** The name of the hidden input that marks AI output in the form. */
    static final String AI_ASSISTED = "aiAssisted";
    /**
     * The name of the hidden input with the drafts. All drafts are one field, because the web server limits the number of
     * parts of a sent form.
     */
    static final String DRAFTS = "drafts";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /**
     * The unsaved text of one language.
     *
     * @param title         the title.
     * @param teaser        the teaser (Markdown).
     * @param text          the text (Markdown).
     * @param titleImageAlt the alternative text of the title image.
     * @param aiAssisted    whether the text holds the output of an AI service.
     */
    public record Draft(String title, String teaser, String text, String titleImageAlt, boolean aiAssisted) {
        /** Normalises the line ends that a browser sends. */
        public Draft {
            title = lines(title).strip();
            teaser = lines(teaser);
            text = lines(text);
            titleImageAlt = lines(titleImageAlt).strip();
        }

        private ArticleVariant variant(final String language) {
            return new ArticleVariant(language, title, teaser, text, titleImageAlt, aiAssisted);
        }
    }

    /**
     * Copies the framings and normalises the line ends that a browser sends.
     */
    public ArticleForm {
        title = lines(title).strip();
        teaser = lines(teaser);
        text = lines(text);
        titleImageAlt = lines(titleImageAlt).strip();
        framings = Map.copyOf(framings);
        drafts = Collections.unmodifiableMap(new LinkedHashMap<>(drafts));
    }

    /**
     * A form without drafts.
     *
     * @param language      the language of the variant.
     * @param title         the title.
     * @param teaser        the teaser.
     * @param text          the text.
     * @param titleImage    the title image, or {@code null}.
     * @param titleImageAlt the alternative text of the title image.
     * @param framings      the framings by image.
     * @param aiAssisted    whether the form holds AI output.
     */
    public ArticleForm(final String language, final String title, final String teaser, final String text,
                       final UUID titleImage, final String titleImageAlt, final Map<UUID, ImageFraming> framings,
                       final boolean aiAssisted) {
        this(language, title, teaser, text, titleImage, titleImageAlt, framings, aiAssisted, Map.of());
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
                parameter.apply("titleImageAlt"), framings, "true".equals(parameter.apply(AI_ASSISTED)),
                drafts(parameter.apply(DRAFTS), language));
    }

    /** The drafts of the languages that the form does not show, in the order of the languages. */
    private static Map<String, Draft> drafts(final String sent, final String shown) {
        Map<String, Draft> drafts = new LinkedHashMap<>();
        if (sent == null) {
            return drafts;
        }
        Map<String, Draft> read;
        try {
            read = JSON.readValue(sent, new TypeReference<Map<String, Draft>>() {
            });
        } catch (JacksonException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unreadable drafts", e);
        }
        for (ArticleLanguage language : ArticleLanguage.values()) {
            Draft draft = read.get(language.code());
            if (draft != null && !language.code().equals(shown)) {
                drafts.put(language.code(), draft);
            }
        }
        return drafts;
    }

    /**
     * @return the drafts as the value of their hidden input.
     */
    public String draftsJson() {
        return JSON.writeValueAsString(drafts);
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
                titleImageAlt, framings, true, drafts);
    }

    /** Whether the shown text is the stored one. */
    private boolean unchanged(final Article article) {
        ArticleVariant stored = stored(article, language);
        return hasTextOf(stored) && stored.titleImageAlt().equals(titleImageAlt) && (!aiAssisted || stored.aiAssisted());
    }

    private Draft current() {
        return new Draft(title, teaser, text, titleImageAlt, aiAssisted);
    }

    /**
     * Shows another language. The unsaved text of the shown one becomes a draft.
     *
     * @param target  the code of the language to show.
     * @param article the stored article.
     * @return the form of that language with its draft, or else with its stored text.
     */
    ArticleForm shown(final String target, final Article article) {
        Map<String, Draft> kept = new LinkedHashMap<>(drafts);
        if (unchanged(article)) {
            kept.remove(language);
        } else {
            kept.put(language, current());
        }
        Draft draft = kept.remove(target);
        if (draft == null) {
            ArticleVariant stored = stored(article, target);
            draft = new Draft(stored.title(), stored.teaser(), stored.text(), stored.titleImageAlt(), false);
        }
        return new ArticleForm(target, draft.title(), draft.teaser(), draft.text(), titleImage, draft.titleImageAlt(),
                framings, draft.aiAssisted(), kept);
    }

    /**
     * @param proposal a proposed text of a language.
     * @return the form with the proposal: in the fields of the shown language, or else as a draft.
     */
    ArticleForm with(final ArticleVariant proposal) {
        Draft draft = new Draft(proposal.title(), proposal.teaser(), proposal.text(), proposal.titleImageAlt(),
                proposal.aiAssisted());
        if (proposal.language().equals(language)) {
            return new ArticleForm(language, draft.title(), draft.teaser(), draft.text(), titleImage,
                    draft.titleImageAlt(), framings, draft.aiAssisted(), drafts);
        }
        Map<String, Draft> changed = new LinkedHashMap<>(drafts);
        changed.put(proposal.language(), draft);
        return new ArticleForm(language, title, teaser, text, titleImage, titleImageAlt, framings, aiAssisted,
                changed);
    }

    /**
     * @param code    a language code.
     * @param article the stored article.
     * @return the variant of the language as the editor sees it: shown, drafted, or stored.
     */
    ArticleVariant variantOf(final String code, final Article article) {
        if (code.equals(language)) {
            return variant();
        }
        Draft draft = drafts.get(code);
        return draft == null ? stored(article, code) : draft.variant(code);
    }

    /**
     * @return the drafts as language variants for the use cases, in the order of the languages.
     */
    List<ArticleVariant> draftVariants() {
        List<ArticleVariant> variants = new ArrayList<>();
        Arrays.stream(ArticleLanguage.values()).map(ArticleLanguage::code).filter(drafts::containsKey)
                .forEach(code -> variants.add(drafts.get(code).variant(code)));
        return variants;
    }

    /**
     * @param article the stored article.
     * @return the codes of the languages with unsaved text.
     */
    Set<String> unsavedLanguages(final Article article) {
        Set<String> unsaved = new LinkedHashSet<>(drafts.keySet());
        if (!unchanged(article)) {
            unsaved.add(language);
        }
        return unsaved;
    }

    /**
     * @return whether the shown language has no text at all.
     */
    boolean isBlank() {
        return title.isBlank() && teaser.isBlank() && text.isBlank() && titleImageAlt.isBlank();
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
        return new ArticleForm(language, "", "", "", titleImage, "", framings, false, drafts);
    }

    /**
     * @param article the stored article.
     * @return the form without a title image that the article does not have any more.
     */
    ArticleForm rebased(final Article article) {
        boolean kept = titleImage == null || article.images().contains(titleImage);
        Map<UUID, ImageFraming> left = new LinkedHashMap<>(framings);
        left.keySet().retainAll(article.images());
        Map<String, Draft> unsaved = new LinkedHashMap<>(drafts);
        unsaved.entrySet().removeIf(draft -> draft.getValue().variant(draft.getKey())
                .equals(article.variants().get(draft.getKey())));
        return new ArticleForm(language, title, teaser, text, kept ? titleImage : null,
                kept ? titleImageAlt : "", left, aiAssisted, unsaved);
    }
}
