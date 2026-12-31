/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleAssistant;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorCommand;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.ArticleNotFoundException;
import de.paladinsinn.torg.cen.application.port.in.AssistRefusedException;
import de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleField;
import de.paladinsinn.torg.cen.domain.ArticleLanguage;
import de.paladinsinn.torg.cen.domain.ArticleRuleException;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.security.EditorCallerFactory;
import de.paladinsinn.torg.cen.web.CenFrame;
import de.paladinsinn.torg.cen.web.CenFrames;
import de.paladinsinn.torg.cen.web.NewsViews;
import de.paladinsinn.torg.core.application.message.UserToastRequested;
import de.paladinsinn.torg.core.application.message.UserToastRequested.Severity;
import de.paladinsinn.torg.core.content.message.UserToasts;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * The editing page of an article (ADR-065). The page is one form, and every button sends all of it, so no action loses
 * unsaved text:
 *
 * <ul>
 *   <li>Saving and releasing store the text, the title image, the framings, and a new image.</li>
 *   <li>Every other action changes only its own part. If the form holds unsaved text, the answer shows the form again
 *       with this text; otherwise it redirects to the editing page.</li>
 *   <li>The last save wins. If another transaction changes the article at the same moment, or if the article has another
 *       state or notice than the page showed, the answer (409) shows the form with the text of the editor and the stored text
 *       beside it; saving again replaces the stored text.</li>
 *   <li>If the article is gone, the answer (404) gives the text back.</li>
 * </ul>
 *
 * <p>The deletion of the text in one language asks for a confirmation on the page itself, so it needs no JavaScript. It
 * discards the text of the form with the stored one; until the confirmation, nothing is lost.</p>
 *
 * <p>The messages about the stored changes come from the events of the use cases ({@link ArticleToastListener}, ADR-024),
 * one for each change, also if a later step of the same click is refused. This class only asks for the messages that are
 * no change: a form that is not stored beside another change, and a cancelled deletion.</p>
 */
@Controller
@RequestMapping("/editor/articles/{id}")
@RequiredArgsConstructor
public class EditorArticleController {
    /** The template of the editing page. */
    static final String VIEW = "cen/pages/editorArticle";
    /** The template of the preview. */
    static final String PREVIEW_TEMPLATE = "cen/pages/editorPreview";
    /** The template of a form whose article is gone. */
    static final String GONE = "cen/pages/editorGone";
    /** The template of an image that was dropped into the text. */
    static final String IMAGE = "cen/fragments/imageItem";

    private static final String PAGE = "page";
    private static final String LANGUAGE = "language";
    private static final String STATE = "state";
    private static final String NOTICE = "notice";
    /** The answers to the question before the deletion of a text. */
    private static final String CONFIRM = "confirm";
    private static final String CANCEL = "cancel";
    /** The codes of {@link ArticleRuleException} with a text of their own below {@code editor.error}. */
    private static final Set<String> DELETION_RULES = Set.of(ArticleRuleException.NO_VARIANT,
            ArticleRuleException.LAST_VARIANT, ArticleRuleException.LAST_COMPLETE);
    private static final MediaType TEXT = new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8);
    /** The marker of the switch of the AI label in the form (ADR-071). */
    static final String AI_LABEL = "aiLabel";
    /** The checkbox of the switch: checked, readers see the AI label. */
    static final String AI_LABEL_SHOWN = "aiLabelShown";
    /** The answer to the question before a formulation replaces unsaved text. */
    private static final String FORMULATION = "formulation";
    /** The field to translate, the value of the button. */
    private static final String TRANSLATE = "translate";
    /** The start of the name of the choice of the target language of a field. */
    private static final String TRANSLATE_TO = "translate-to-";
    /** The proposal to save, the value of the button. */
    private static final String APPLY = "apply";
    /** The toast after a formulation or a translation. */
    static final String AI_DONE = "editor.message.ai-done";
    /** The toast after a text was cut to its longest length. */
    static final String AI_SHORTENED = "editor.message.ai-shortened";

    private final ArticleEditorQuery articles;
    private final ArticleEditorCommand editor;
    private final EditorCallerFactory callers;
    private final EditorImages images;
    private final EditorViews views;
    private final NewsViews news;
    private final CenFrames frames;

    /**
     * @param article the id of an article.
     * @return its editing page, without the context path.
     */
    static String path(final UUID article) {
        return "/editor/articles/" + article;
    }

    /**
     * A sent form.
     *
     * @param id      the id of the article.
     * @param caller  the editor.
     * @param owner   the ID of the user profile of the editor, the owner of new images; {@code null} without a profile.
     * @param view    the stored article; {@code null} if it is missing or outside the scope of the editor.
     * @param form    the form.
     * @param seen    what the page showed about the article.
     * @param request the request.
     * @param locale  the language of the page.
     */
    private record Submission(UUID id, EditorCaller caller, String owner, EditorArticleView view, ArticleForm form,
                              SeenArticle seen, HttpServletRequest request, Locale locale) {
    }

    private Submission submission(final UUID id, final Authentication authentication,
                                  final HttpServletRequest request, final Locale locale) {
        EditorCaller caller = callers.from(authentication);
        EditorArticleView view = articles.article(caller, id).orElse(null);
        ArticleForm form = ArticleForm.read(request::getParameter, language(request.getParameter(LANGUAGE)),
                view == null ? List.of() : view.article().images());
        return new Submission(id, caller, Objects.toString(caller.profileId(), null), view, form, seen(request),
                request, locale);
    }

    /** What the page showed. Without a readable value, the use case refuses a command that needs it. */
    private static SeenArticle seen(final HttpServletRequest request) {
        return new SeenArticle(constant(ArticleState.values(), request.getParameter(STATE)),
                constant(SourceNotice.values(), request.getParameter(NOTICE)));
    }

    private static <E extends Enum<E>> E constant(final E[] values, final String name) {
        return Arrays.stream(values).filter(value -> value.name().equals(name)).findFirst().orElse(null);
    }

    private static String language(final String code) {
        return ArticleLanguage.of(code).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)).code();
    }

    /**
     * Runs an action of the form and answers a missing article and a concurrent change.
     */
    private ModelAndView run(final Submission sent, final Function<Submission, ModelAndView> action) {
        if (sent.view() == null) {
            return gone(sent);
        }
        try {
            return action.apply(sent);
        } catch (ArticleNotFoundException e) {
            return gone(sent);
        } catch (ConcurrentArticleChangeException | ConcurrencyFailureException e) {
            return conflict(sent);
        }
    }

    /**
     * @param id             the id of the article.
     * @param language       the language to edit; {@code en} without one.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return the editing page.
     */
    @GetMapping
    public ModelAndView edit(@PathVariable("id") final UUID id,
                             @RequestParam(name = LANGUAGE, defaultValue = ArticleLanguage.DEFAULT)
                             final String language,
                             final Authentication authentication, final HttpServletRequest request,
                             final Locale locale) {
        EditorCaller caller = callers.from(authentication);
        EditorArticleView view = articles.article(caller, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        ArticleForm form = ArticleForm.of(view.article(), language(language));
        return new ModelAndView(VIEW, PAGE, views.article(caller, frame(request, locale, view, form.language()), view,
                EditorViews.Rendering.of(form, List.of()).withResult(UserToasts.waitFor(request)), ""));
    }

    /**
     * Saves the text, the title image, the framings, and a new image.
     *
     * @param id             the id of the article.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return a redirect to the editing page, or the page with errors.
     */
    @PostMapping("/save")
    public ModelAndView save(@PathVariable("id") final UUID id, final Authentication authentication,
                             final HttpServletRequest request, final Locale locale) {
        return run(submission(id, authentication, request, locale), sent -> store(sent, false));
    }

    /**
     * Saves the form and releases the article for publication.
     *
     * @param id             the id of the article.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return a redirect to the editing page, or the page with errors.
     */
    @PostMapping("/release")
    public ModelAndView release(@PathVariable("id") final UUID id, final Authentication authentication,
                                final HttpServletRequest request, final Locale locale) {
        return run(submission(id, authentication, request, locale), sent -> store(sent, true));
    }

    private ModelAndView store(final Submission sent, final boolean release) {
        // The use cases check it again; this check also protects the framings, which belong to the images.
        if (!sent.seen().equals(SeenArticle.of(sent.view().article()))) {
            return conflict(sent);
        }
        MessageLocalizer t = frame(sent).page().t();
        ArticleForm form = sent.form();
        List<FieldError> errors = tooLong(t, form);
        EditorImages.NewImage upload = EditorImages.read(sent.request());
        UUID added = null;
        if (errors.isEmpty() && upload.isPresent()) {
            try {
                added = images.store(upload, sent.owner());
            } catch (ImageInputException refused) {
                errors.add(new FieldError(refused.getField(), t.text(refused.getKey())));
            }
        }
        if (!errors.isEmpty()) {
            return page(sent, sent.view(), EditorViews.Rendering.of(form, errors), HttpStatus.UNPROCESSABLE_CONTENT);
        }
        SeenArticle seen = sent.seen();
        try {
            if (added != null) {
                seen = SeenArticle.of(attach(sent, added));
            }
            Article stored = sent.view().article();
            if (!release || stored.state() == ArticleState.WITHDRAWN || !form.matches(stored)) {
                seen = SeenArticle.of(editor.saveContent(sent.caller(), sent.id(), seen, form.variant(),
                        form.titleImage()));
            }
            seen = aiLabel(sent, seen);
            images.frame(sent.id(), form.framings(), sent.owner());
            if (release) {
                editor.release(sent.caller(), sent.id(), seen);
            }
            return redirect(sent);
        } catch (ArticleRuleException rule) {
            return refused(sent, rule);
        }
    }

    /**
     * Stores the switch of the AI label if the page showed it and the editor changed it (ADR-071). The page sends the
     * marker {@value #AI_LABEL} with the switch, because a browser sends no unchecked checkbox.
     */
    private SeenArticle aiLabel(final Submission sent, final SeenArticle seen) {
        if (sent.request().getParameter(AI_LABEL) == null) {
            return seen;
        }
        boolean hidden = !"true".equals(sent.request().getParameter(AI_LABEL_SHOWN));
        if (hidden == sent.view().article().aiLabelHidden()) {
            return seen;
        }
        return SeenArticle.of(editor.setAiLabelHidden(sent.caller(), sent.id(), seen, hidden));
    }

    /** Attaches a stored image; an image that no article takes is deleted again. */
    private Article attach(final Submission sent, final UUID image) {
        try {
            return editor.attachImage(sent.caller(), sent.id(), sent.seen(), image);
        } catch (RuntimeException refused) {
            images.delete(image, sent.owner());
            throw refused;
        }
    }

    private static List<FieldError> tooLong(final MessageLocalizer t, final ArticleForm form) {
        List<FieldError> errors = new ArrayList<>();
        tooLong(errors, t, FieldError.TITLE, form.title(), ArticleVariant.MAX_TITLE);
        tooLong(errors, t, FieldError.TEASER, form.teaser(), ArticleVariant.MAX_TEASER);
        tooLong(errors, t, FieldError.TEXT_ID, form.text(), ArticleVariant.MAX_TEXT);
        tooLong(errors, t, FieldError.TITLE_IMAGE_ALT, form.titleImageAlt(), ArticleVariant.MAX_ALT);
        return errors;
    }

    private static void tooLong(final List<FieldError> errors, final MessageLocalizer t, final String field,
                                final String value, final int max) {
        if (value.length() > max) {
            errors.add(new FieldError(field, t.text("editor.error.too-long." + field, value.length(), max)));
        }
    }

    /** Shows the violated rule of the articles; the commands before it stay done. */
    private ModelAndView refused(final Submission sent, final ArticleRuleException rule) {
        EditorArticleView view = articles.article(sent.caller(), sent.id())
                .orElseThrow(() -> new ArticleNotFoundException(sent.id()));
        MessageLocalizer t = frame(sent).page().t();
        ArticleForm form = sent.form();
        List<FieldError> errors = new ArrayList<>();
        if (ArticleRuleException.INCOMPLETE.equals(rule.getCode())) {
            missing(errors, t, FieldError.TITLE, form.title());
            missing(errors, t, FieldError.TEASER, form.teaser());
            missing(errors, t, FieldError.TEXT_ID, form.text());
        } else if (ArticleRuleException.IMAGE_NOT_ATTACHED.equals(rule.getCode())) {
            errors.add(new FieldError(FieldError.TITLE_IMAGE, t.text("editor.error.title-image")));
        } else if (DELETION_RULES.contains(rule.getCode())) {
            errors.add(new FieldError(FieldError.PAGE, t.text("editor.error." + rule.getCode())));
        } else if (ArticleRuleException.OPERATIVE_CONSENT.equals(rule.getCode())) {
            errors.add(new FieldError(FieldError.PAGE, t.text("editor.error.operative-consent")));
        } else if (ArticleRuleException.LINK_CONSENT.equals(rule.getCode())) {
            Set<SourceRef> shown = articles.linkedOperatives(form.variant());
            // The links may be in another language than the shown one, so the error names each of them.
            rule.getOperatives().forEach(operative -> errors.add(new FieldError(
                    shown.contains(operative) ? FieldError.TEXT_ID : FieldError.PAGE,
                    t.text("editor.error.link-consent", articles.dcisUrl(operative)))));
        } else {
            errors.add(new FieldError(FieldError.PAGE, t.text("editor.error.state")));
        }
        boolean partlyStored = UserToasts.waitFor(sent.request());
        if (partlyStored && !isStored(form, view.article())) {
            ask(sent, Severity.WARNING, ArticleToastListener.UNSAVED);
        }
        return page(sent, view, EditorViews.Rendering.of(form, errors),
                HttpStatus.UNPROCESSABLE_CONTENT, partlyStored);
    }

    private static void missing(final List<FieldError> errors, final MessageLocalizer t, final String field,
                                final String value) {
        if (value.isBlank()) {
            errors.add(new FieldError(field, t.text("editor.error.missing." + field)));
        }
    }

    /**
     * Withdraws a released article. Unsaved text stays in the form and is not published.
     *
     * @param id             the id of the article.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return the editing page.
     */
    @PostMapping("/withdraw")
    public ModelAndView withdraw(@PathVariable("id") final UUID id, final Authentication authentication,
                                 final HttpServletRequest request, final Locale locale) {
        return run(submission(id, authentication, request, locale), sent -> change(sent,
                () -> editor.withdraw(sent.caller(), id)));
    }

    /**
     * Removes the notice about the source object.
     *
     * @param id             the id of the article.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return the editing page.
     */
    @PostMapping("/acknowledge")
    public ModelAndView acknowledge(@PathVariable("id") final UUID id, final Authentication authentication,
                                    final HttpServletRequest request, final Locale locale) {
        return run(submission(id, authentication, request, locale), sent -> change(sent,
                () -> editor.acknowledgeNotice(sent.caller(), id, sent.seen())));
    }

    /**
     * Deletes the text in the language of the form in two steps. The first request only asks: the page shows the
     * question with the form and its unsaved text. The answer {@code confirm} deletes the text, {@code cancel} keeps
     * it.
     *
     * @param id             the id of the article.
     * @param answer         the answer to the question; empty for the first request.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return the editing page.
     */
    @PostMapping("/delete-variant")
    public ModelAndView deleteVariant(@PathVariable("id") final UUID id,
                                      @RequestParam(name = "deletion", defaultValue = "") final String answer,
                                      final Authentication authentication, final HttpServletRequest request,
                                      final Locale locale) {
        return run(submission(id, authentication, request, locale), sent -> {
            ArticleForm form = sent.form();
            if (CONFIRM.equals(answer)) {
                return change(sent,
                        () -> editor.deleteVariant(sent.caller(), id, sent.seen(), form.language()),
                        ArticleForm::withoutText);
            }
            Article stored = sent.view().article();
            if (CANCEL.equals(answer)) {
                ask(sent, isStored(form, stored) ? Severity.INFO : Severity.WARNING, ArticleToastListener.KEPT);
                return page(sent, sent.view(), EditorViews.Rendering.of(form, List.of()), HttpStatus.OK);
            }
            return stored.deletionProblem(form.language())
                    .map(code -> refused(sent, new ArticleRuleException(code)))
                    .orElseGet(() -> page(sent, sent.view(), EditorViews.Rendering.deletion(form), HttpStatus.OK));
        });
    }

    /**
     * Adds an image by upload or from another website.
     *
     * @param id             the id of the article.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return the editing page.
     */
    @PostMapping("/images")
    public ModelAndView addImage(@PathVariable("id") final UUID id, final Authentication authentication,
                                 final HttpServletRequest request, final Locale locale) {
        return run(submission(id, authentication, request, locale), sent -> change(sent,
                () -> attach(sent, images.store(EditorImages.read(request), sent.owner()))));
    }

    /**
     * Removes an image from the article and deletes it. A text that shows it keeps its alternative text.
     *
     * @param id             the id of the article.
     * @param image          the id of the image.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return the editing page.
     */
    @PostMapping("/images/{image}/remove")
    public ModelAndView removeImage(@PathVariable("id") final UUID id, @PathVariable("image") final UUID image,
                                    final Authentication authentication, final HttpServletRequest request,
                                    final Locale locale) {
        return run(submission(id, authentication, request, locale), sent -> {
            if (!sent.view().article().images().contains(image)) {
                return conflict(sent);
            }
            return change(sent, () -> {
                Article changed = editor.detachImage(sent.caller(), id, sent.seen(), image);
                images.delete(image, sent.owner());
                return changed;
            });
        });
    }

    /** A command that changes only its own part of the article. */
    @FunctionalInterface
    private interface Command {
        Article run();
    }

    private ModelAndView change(final Submission sent, final Command command) {
        return change(sent, command, UnaryOperator.identity());
    }

    /** Runs the command; {@code left} is what the command leaves of the form. */
    private ModelAndView change(final Submission sent, final Command command,
                                final UnaryOperator<ArticleForm> left) {
        Article changed;
        try {
            changed = command.run();
        } catch (ArticleRuleException rule) {
            return refused(sent, rule);
        } catch (ImageInputException refused) {
            MessageLocalizer t = frame(sent).page().t();
            return page(sent, sent.view(), EditorViews.Rendering.of(sent.form(),
                    List.of(new FieldError(refused.getField(), t.text(refused.getKey())))),
                    HttpStatus.UNPROCESSABLE_CONTENT);
        }
        ArticleForm form = left.apply(sent.form()).rebased(changed);
        if (isStored(form, changed)) {
            return redirect(sent);
        }
        ask(sent, Severity.WARNING, ArticleToastListener.UNSAVED);
        EditorArticleView view = new EditorArticleView(changed, sent.view().source(), sent.view().dcisUrl());
        return page(sent, view, EditorViews.Rendering.of(form, List.of()), HttpStatus.OK,
                changed.images().size() > sent.view().article().images().size());
    }

    private boolean isStored(final ArticleForm form, final Article article) {
        return form.matches(article) && !images.anyChanged(form.framings());
    }

    /** Asks for the toast of a message that is no change; a change has an event instead. */
    private static void ask(final Submission sent, final Severity severity, final String code) {
        UserToasts.publish(sent.request(), UserToastRequested.of(severity, code));
    }

    /**
     * Writes the English text with the AI service from the source object (ADR-071). The result goes into the unsaved form;
     * the editor reads it and saves it. If the form holds unsaved text, the page asks first: the answer {@code confirm}
     * writes, {@code cancel} keeps the text.
     *
     * @param id             the id of the article.
     * @param answer         the answer to the question; empty for the first request.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return the editing page with the proposal in the form.
     */
    @PostMapping("/formulate")
    public ModelAndView formulate(@PathVariable("id") final UUID id,
                                  @RequestParam(name = FORMULATION, defaultValue = "") final String answer,
                                  final Authentication authentication, final HttpServletRequest request,
                                  final Locale locale) {
        return run(submission(id, authentication, request, locale), sent -> {
            ArticleAssistant ai = assistant(sent);
            ArticleForm form = sent.form();
            if (!ArticleLanguage.DEFAULT.equals(form.language())) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
            if (CANCEL.equals(answer)) {
                return page(sent, sent.view(), EditorViews.Rendering.of(form, List.of()), HttpStatus.OK);
            }
            if (!CONFIRM.equals(answer) && !form.matches(sent.view().article())) {
                return page(sent, sent.view(), EditorViews.Rendering.formulation(form), HttpStatus.OK);
            }
            try {
                ArticleAssistant.Formulation proposal = ai.formulate(sent.caller(), id);
                ask(sent, Severity.INFO, AI_DONE);
                if (proposal.shortened()) {
                    ask(sent, Severity.WARNING, AI_SHORTENED);
                }
                return page(sent, sent.view(), EditorViews.Rendering.of(form.withProposal(proposal.variant()),
                        List.of()), HttpStatus.OK);
            } catch (AssistRefusedException refused) {
                return page(sent, sent.view(), EditorViews.Rendering.of(form, assistErrors(sent, refused,
                        FieldError.PAGE)), HttpStatus.UNPROCESSABLE_CONTENT);
            }
        });
    }

    /**
     * Translates the text of one field of the form, also an unsaved one, into one other language or into all others
     * (ADR-071). Each language is one request; a failed language leaves the others. The translations wait in the form for
     * the decision of the editor.
     *
     * @param id             the id of the article.
     * @param field          the code of the field.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return the editing page with the translations.
     */
    @PostMapping("/translate")
    public ModelAndView translate(@PathVariable("id") final UUID id,
                                  @RequestParam(name = TRANSLATE, defaultValue = "") final String field,
                                  final Authentication authentication, final HttpServletRequest request,
                                  final Locale locale) {
        return run(submission(id, authentication, request, locale), sent -> {
            ArticleAssistant ai = assistant(sent);
            ArticleField chosen = ArticleField.of(field)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            ArticleForm form = sent.form();
            String target = Objects.toString(request.getParameter(TRANSLATE_TO + chosen.code()), "");
            List<String> targets = EditorViews.ALL_LANGUAGES.equals(target)
                    ? Arrays.stream(ArticleLanguage.values()).map(ArticleLanguage::code).toList() : List.of(target);
            List<TranslationProposal> proposals = new ArrayList<>(TranslationProposal.read(request::getParameter));
            MessageLocalizer t = frame(sent).page().t();
            List<FieldError> errors = new ArrayList<>();
            String anchor = "f-translate-" + chosen.code();
            try {
                ArticleAssistant.Translation translation = ai.translate(sent.caller(), id, chosen, form.language(),
                        form.field(chosen), targets);
                translation.texts().forEach((language, text) -> {
                    proposals.removeIf(known -> known.language().equals(language) && known.field() == chosen);
                    proposals.add(new TranslationProposal(language, chosen, text));
                });
                translation.failures().forEach((language, reason) -> errors.add(new FieldError(anchor,
                        t.text("editor.ai.translate.failed", t.languageName(Locale.forLanguageTag(language)),
                                t.text("editor.ai.error." + reason)))));
                if (!translation.texts().isEmpty()) {
                    ask(sent, Severity.INFO, AI_DONE);
                }
                if (!translation.shortened().isEmpty()) {
                    ask(sent, Severity.WARNING, AI_SHORTENED);
                }
            } catch (AssistRefusedException refused) {
                errors.addAll(assistErrors(sent, refused, anchor));
            }
            return page(sent, sent.view(), EditorViews.Rendering.of(form, errors)
                    .withProposals(proposals, Map.of()), errors.isEmpty() ? HttpStatus.OK : HttpStatus.UNPROCESSABLE_CONTENT);
        });
    }

    /**
     * Saves a translation of the AI service into the field of its language (ADR-071). Existing text of that field is
     * replaced only with the confirmation of the editor. The form of the page keeps its unsaved text and the other
     * translations.
     *
     * @param id             the id of the article.
     * @param key            the key of the translation, for example {@code de-title}.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return the editing page.
     */
    @PostMapping("/translations/apply")
    public ModelAndView applyTranslation(@PathVariable("id") final UUID id,
                                         @RequestParam(name = APPLY, defaultValue = "") final String key,
                                         final Authentication authentication, final HttpServletRequest request,
                                         final Locale locale) {
        return run(submission(id, authentication, request, locale), sent -> {
            List<TranslationProposal> proposals = new ArrayList<>(TranslationProposal.read(request::getParameter));
            TranslationProposal chosen = proposals.stream().filter(proposal -> proposal.key().equals(key)).findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            Article stored = sent.view().article();
            ArticleVariant target = stored.variants().getOrDefault(chosen.language(),
                    new ArticleVariant(chosen.language(), "", "", ""));
            String existing = target.field(chosen.field());
            MessageLocalizer t = frame(sent).page().t();
            String problem = null;
            if (chosen.text().length() > chosen.field().maxLength()) {
                problem = t.text("editor.ai.apply.too-long", chosen.text().length(), chosen.field().maxLength());
            } else if (!existing.isBlank() && !existing.equals(chosen.text())
                    && !"true".equals(request.getParameter(chosen.replaceName()))) {
                problem = t.text("editor.ai.apply.confirm");
            }
            if (problem != null) {
                return page(sent, sent.view(), EditorViews.Rendering.of(sent.form(), List.of())
                        .withProposals(proposals, Map.of(chosen.key(), problem)), HttpStatus.UNPROCESSABLE_CONTENT);
            }
            Article changed;
            try {
                changed = editor.saveVariant(sent.caller(), id, sent.seen(),
                        target.withField(chosen.field(), chosen.text()).withAiAssisted(true));
            } catch (ArticleRuleException rule) {
                return refused(sent, rule);
            }
            proposals.remove(chosen);
            EditorArticleView view = new EditorArticleView(changed, sent.view().source(), sent.view().dcisUrl(),
                    sent.view().team());
            return page(sent, view, EditorViews.Rendering.of(sent.form().rebased(changed), List.of())
                    .withProposals(proposals, Map.of()), HttpStatus.OK);
        });
    }

    /** The AI assistance; without an AI service, its addresses do not exist. */
    private ArticleAssistant assistant(final Submission sent) {
        return views.assistant().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** The errors of a refused AI request; a missing consent names each operative. */
    private List<FieldError> assistErrors(final Submission sent, final AssistRefusedException refused,
                                          final String field) {
        MessageLocalizer t = frame(sent).page().t();
        if (refused.getOperatives().isEmpty()) {
            return List.of(new FieldError(field, t.text("editor.ai.error." + refused.getReason())));
        }
        return refused.getOperatives().stream().map(operative -> new FieldError(field,
                t.text("editor.ai.error.consent-of", articles.dcisUrl(operative)))).toList();
    }

    /**
     * Stores an image that was dropped on the Markdown editor or pasted into it. The page keeps its unsaved text, and its
     * script names the result: the answer is no page, so it shows no toast of the event.
     *
     * @param id             the id of the article.
     * @param authentication the authentication of the editor.
     * @param request        the request with the file.
     * @param locale         the language of the page.
     * @return the image for the list of the page; an error as text.
     */
    @PostMapping("/images/inline")
    public Object inlineImage(@PathVariable("id") final UUID id, final Authentication authentication,
                              final HttpServletRequest request, final Locale locale) {
        Submission sent = submission(id, authentication, request, locale);
        if (sent.view() == null) {
            return error(HttpStatus.NOT_FOUND, sent, "editor.gone.title");
        }
        try {
            Article changed = attach(sent,
                    images.store(EditorImages.read(request), sent.owner()));
            CenFrame frame = frame(sent).page();
            return new ModelAndView(IMAGE, "item", views.image(frame.t(), frame.ctx(), changed,
                    changed.images().getLast(), changed.images().size(), changed.state(), null));
        } catch (ImageInputException refused) {
            return error(HttpStatus.UNPROCESSABLE_CONTENT, sent, refused.getKey());
        } catch (ConcurrentArticleChangeException | ConcurrencyFailureException e) {
            return error(HttpStatus.CONFLICT, sent, "editor.error.inline-conflict");
        }
    }

    private ResponseEntity<String> error(final HttpStatus status, final Submission sent, final String key) {
        CenFrame frame = frames.frame(sent.request(), sent.locale(), null, null);
        return ResponseEntity.status(status).contentType(TEXT).body(frame.t().text(key));
    }

    /**
     * Searches a DCIS object and checks a Torg Codex address without JavaScript.
     *
     * @param id             the id of the article.
     * @param linkQuery      a part of the name of the DCIS object.
     * @param codexUrl       the address in the Torg Codex.
     * @param codexText      the text of the Torg Codex link.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return the editing page with the unsaved text and the links.
     */
    @PostMapping("/links")
    public ModelAndView links(@PathVariable("id") final UUID id,
                              @RequestParam(name = "linkQuery", defaultValue = "") final String linkQuery,
                              @RequestParam(name = "codexUrl", defaultValue = "") final String codexUrl,
                              @RequestParam(name = "codexText", defaultValue = "") final String codexText,
                              final Authentication authentication, final HttpServletRequest request,
                              final Locale locale) {
        return run(submission(id, authentication, request, locale), sent -> {
            boolean valid = articles.isCodexLink(codexUrl);
            List<FieldError> errors = valid || codexUrl.isBlank() ? List.of() : List.of(new FieldError(
                    FieldError.CODEX_URL, frame(sent).page().t().text("editor.error.codex-link")));
            CodexLink codex = new CodexLink(codexUrl, codexText, valid ? MarkdownLinks.link(codexText, codexUrl) : null);
            return page(sent, sent.view(), EditorViews.Rendering.links(sent.form(), errors, linkQuery, codex),
                    errors.isEmpty() ? HttpStatus.OK : HttpStatus.UNPROCESSABLE_CONTENT);
        });
    }

    /**
     * Shows the unsaved form as readers will see it, with the templates and the Markdown pipeline of the public pages.
     *
     * @param id             the id of the article.
     * @param authentication the authentication of the editor.
     * @param request        the request.
     * @param locale         the language of the page.
     * @return the preview, or the editing page with errors.
     */
    @PostMapping("/preview")
    public ModelAndView preview(@PathVariable("id") final UUID id, final Authentication authentication,
                                final HttpServletRequest request, final Locale locale) {
        return run(submission(id, authentication, request, locale), sent -> {
            ArticleForm form = sent.form();
            EditorFrame frame = frame(sent);
            List<FieldError> errors = tooLong(frame.page().t(), form);
            if (!errors.isEmpty()) {
                return page(sent, sent.view(), EditorViews.Rendering.of(form, errors),
                        HttpStatus.UNPROCESSABLE_CONTENT);
            }
            var preview = articles.preview(sent.caller(), id, form.variant(), form.titleImage())
                    .orElseThrow(() -> new ArticleNotFoundException(id));
            CenFrame page = frame.page().withTitle(frame.page().t().text("editor.preview.title", form.title()));
            NewsViews reader = news.withFramings(form.framings());
            return new ModelAndView(PREVIEW_TEMPLATE, PAGE, new PreviewPage(reader.article(page, preview.detail()),
                    reader.teaser(page, preview.teaser())));
        });
    }

    private EditorFrame frame(final Submission sent) {
        return frame(sent.request(), sent.locale(), sent.view(), sent.form().language());
    }

    private EditorFrame frame(final HttpServletRequest request, final Locale locale, final EditorArticleView view,
                              final String language) {
        CenFrame page = frames.frame(request, locale, null, view.article().faction(), path(view.article().id()),
                Map.of(LANGUAGE, language));
        return EditorFrame.of(page.withTitle(page.t().text("editor.article.title", EditorViews.heading(page.t(), view))),
                request);
    }

    private ModelAndView page(final Submission sent, final EditorArticleView view,
                              final EditorViews.Rendering rendering, final HttpStatus status) {
        return page(sent, view, rendering, status, false);
    }

    /**
     * The address of a new image stays in its field until the image is added. An image is the first change of a request,
     * so a refused request with a message about a change added it.
     */
    private ModelAndView page(final Submission sent, final EditorArticleView view,
                              final EditorViews.Rendering rendering, final HttpStatus status,
                              final boolean imageAdded) {
        EditorFrame frame = frame(sent.request(), sent.locale(), view, sent.form().language());
        String imageUrl = imageAdded ? "" : EditorImages.read(sent.request()).url();
        ModelAndView page = new ModelAndView(VIEW, PAGE, views.article(sent.caller(), frame, view,
                rendering.withResult(UserToasts.waitFor(sent.request())), imageUrl));
        page.setStatus(status);
        return page;
    }

    private static ModelAndView redirect(final Submission sent) {
        return new ModelAndView("redirect:" + path(sent.id()) + "?" + LANGUAGE + "=" + sent.form().language());
    }

    private ModelAndView conflict(final Submission sent) {
        EditorArticleView view = articles.article(sent.caller(), sent.id()).orElse(null);
        if (view == null) {
            return gone(sent);
        }
        return page(sent, view, EditorViews.Rendering.conflict(sent.form().rebased(view.article())),
                HttpStatus.CONFLICT, UserToasts.waitFor(sent.request()));
    }

    private ModelAndView gone(final Submission sent) {
        CenFrame frame = frames.frame(sent.request(), sent.locale(), null, null, EditorWorkListController.PATH, Map.of());
        ModelAndView page = new ModelAndView(GONE, PAGE, new GonePage(frame.withTitle(
                frame.t().text("editor.gone.title")), frame.ctx() + EditorWorkListController.PATH, sent.form()));
        page.setStatus(HttpStatus.NOT_FOUND);
        return page;
    }
}
