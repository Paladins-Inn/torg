/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.core.content.image.web.ImageFieldView;
import de.paladinsinn.torg.core.content.markdown.MarkdownEditorView;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.List;
import java.util.Objects;

/**
 * The model of the editing page {@code cen/pages/editorArticle.jte} (ADR-065).
 *
 * @param frame       the page frame.
 * @param path        the path of the article in the editor area; the targets of the buttons lie below it.
 * @param heading     the title of the article in the work list.
 * @param state       the state and what it means for readers.
 * @param actions     the actions that the state allows.
 * @param publicUrl   the public page of a released article, or {@code null}.
 * @param notice      the notice about the source object, or {@code null}.
 * @param seen      what this page shows about the article; the form sends it back.
 * @param result      whether the page shows toasts about an action; the notice is no toast beside them.
 * @param errors      the errors of the form.
 * @param languages   the languages with their variants.
 * @param form        the content of the form.
 * @param unsaved     whether the form differs from the stored article, so the page warns before it is left.
 * @param teaser      the Markdown editor of the teaser.
 * @param text        the Markdown editor of the text.
 * @param images      the images of the article.
 * @param newImage    the image field for a new image.
 * @param links       the matches of the DCIS link search without JavaScript, or {@code null}.
 * @param linkQuery   the searched name.
 * @param codexLink   the input of a Torg Codex link.
 * @param conflict    what a change of the article since the editor read it means; {@code null} without one.
 * @param stored      the stored text after a concurrent change; {@code null} if it equals that of the form.
 * @param original    the English variant beside a translation, or {@code null}.
 * @param deletion    the deletion of the stored text in the language of the form, or {@code null} if there is none.
 * @param source      the facts of the source object.
 * @param assist      the AI functions of the page and the AI label (ADR-071).
 */
public record EditArticlePage(EditorFrame frame, String path, String heading, String state, Actions actions,
                              String publicUrl, String notice, SeenArticle seen, boolean result,
                              List<FieldError> errors,
                              List<LanguageTab> languages, ArticleForm form, boolean unsaved,
                              MarkdownEditorView teaser, MarkdownEditorView text, List<ImageItem> images, ImageFieldView newImage,
                              LinkResults links, String linkQuery, CodexLink codexLink, String conflict,
                              StoredText stored, StoredText original, Deletion deletion,
                              SourceFacts source, Assist assist) {
    /**
     * Copies the lists.
     */
    public EditArticlePage {
        errors = List.copyOf(errors);
        languages = List.copyOf(languages);
        images = List.copyOf(images);
    }

    /**
     * @return the texts in the language of the page.
     */
    public MessageLocalizer t() {
        return frame.page().t();
    }

    /**
     * @param field the id of a field.
     * @return the error of the field, or {@code null}.
     */
    public String error(final String field) {
        return errors.stream().filter(error -> error.field().equals(field)).map(FieldError::text).findFirst()
                .orElse(null);
    }

    /**
     * @param hint  the id of the hint; {@code null} for none.
     * @param field the id of the field.
     * @return the ids that describe the field: its error and its hint; {@code null} for none.
     */
    public String describedBy(final String hint, final String field) {
        String ids = (error(field) == null ? "" : field + "-error ") + Objects.toString(hint, "");
        return ids.isBlank() ? null : ids.strip();
    }

    /**
     * The actions that the state allows, besides saving and the preview.
     *
     * @param release  whether the article can be released.
     * @param withdraw whether the article can be withdrawn; saving then changes the public article.
     */
    public record Actions(boolean release, boolean withdraw) {
    }

    /**
     * A language of the article, shown as a flag. The name of the language is only the text alternative of the flag.
     *
     * @param href    the editing page in the language.
     * @param tag     the language code.
     * @param label   the name of the language in the language itself.
     * @param flagUrl the URL of the flag.
     * @param status  whether the variant exists and is complete.
     * @param current whether the page edits this language.
     */
    public record LanguageTab(String href, String tag, String label, String flagUrl, String status,
                              boolean current) {
    }

    /**
     * An image of the article, the model of {@code cen/fragments/imageItem.jte}.
     *
     * @param t       the texts of the page.
     * @param id      the id of the image.
     * @param number  the number of the image on the page, which names its controls.
     * @param state   the state of the article, for the form.
     * @param title   whether it is the chosen title image.
     * @param path    the path of the article in the editor area.
     * @param field   the image field that frames the image.
     */
    public record ImageItem(MessageLocalizer t, String id, int number, ArticleState state, boolean title, String path,
                            ImageFieldView field) {
        /**
         * @return the address of the image in Markdown.
         */
        public String reference() {
            return "image:" + id;
        }
    }

    /**
     * A stored variant to read beside the form.
     *
     * @param language the language code.
     * @param title    the title.
     * @param teaser   the teaser (Markdown).
     * @param text     the text (Markdown).
     */
    public record StoredText(String language, String title, String teaser, String text) {
    }

    /**
     * The deletion of the text in one language.
     *
     * @param question the question with the name of the language.
     * @param asked    whether the page asks the question now.
     */
    public record Deletion(String question, boolean asked) {
    }

    /**
     * The facts of the source object.
     *
     * @param facts    the short facts: a name and a value each.
     * @param summary  the description, or {@code null}.
     * @param longText the long text, or {@code null}.
     * @param dcisUrl  the object in the DCIS.
     * @param imageUrl the image of the object in the DCIS, or {@code null}.
     * @param team     the members of the team of a debrief or report.
     */
    public record SourceFacts(List<Fact> facts, String summary, String longText, String dcisUrl, String imageUrl,
                              List<Member> team) {
        /**
         * Copies the facts and the team.
         */
        public SourceFacts {
            facts = List.copyOf(facts);
            team = List.copyOf(team);
        }
    }

    /**
     * A member of the team of the source object.
     *
     * @param name        the name of the operative.
     * @param dcisUrl     the page of the operative in the DCIS.
     * @param outcome     the personal outcome, or {@code null}.
     * @param description the personal debrief, or {@code null}.
     * @param aiConsent   the text whether the consent covers the AI processing.
     */
    public record Member(String name, String dcisUrl, String outcome, String description, String aiConsent) {
    }

    /**
     * The AI functions of the page (ADR-071).
     *
     * @param available    whether the AI service is configured; without it, the page shows no AI button.
     * @param formulate    whether the page offers the formulation: the AI service exists, the form is English, and the
     *                     source object can be written about.
     * @param data         what a formulation sends to the AI service, or {@code null}.
     * @param omitted      the note about the team members that a formulation leaves out, or {@code null}.
     * @param asked        whether the page asks before the formulation replaces unsaved text.
     * @param targets      the languages that a field can be translated into, with the choice of all.
     * @param proposals    the translations that wait for the decision of the editor.
     * @param aiAssisted   whether the form holds AI output; the form sends it back.
     * @param labelSwitch  whether the page shows the switch of the AI label: the article or the form holds AI output.
     * @param labelShown   whether readers see the AI label.
     */
    public record Assist(boolean available, boolean formulate, String data, String omitted, boolean asked,
                         List<Choice> targets, List<Proposal> proposals, boolean aiAssisted, boolean labelSwitch,
                         boolean labelShown) {
        /**
         * Copies the lists.
         */
        public Assist {
            targets = List.copyOf(targets);
            proposals = List.copyOf(proposals);
        }
    }

    /**
     * A target language of a translation.
     *
     * @param value the language code, or {@code all}.
     * @param label the name of the language.
     */
    public record Choice(String value, String label) {
    }

    /**
     * A translation that waits for the decision of the editor. It is part of the form until the editor saves it into its
     * language or leaves the page.
     *
     * @param id          the id of the text area.
     * @param name        the name of the text area.
     * @param language    the language code of the translation.
     * @param label       the language and the field, for the label.
     * @param text        the translation.
     * @param replaces    the text that the translation would replace, or {@code null} if the field is empty.
     * @param replaceName the name of the checkbox that confirms the replacement.
     * @param apply       the value of the button that saves the translation.
     * @param error       the error of the translation, or {@code null}.
     */
    public record Proposal(String id, String name, String language, String label, String text, String replaces,
                           String replaceName, String apply, String error) {
    }

    /**
     * A fact of the source object.
     *
     * @param name  the name.
     * @param value the value.
     */
    public record Fact(String name, String value) {
    }
}
