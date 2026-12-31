/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.ArticleAssistant;
import de.paladinsinn.torg.cen.application.port.in.ArticleEditorQuery;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleSummary;
import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.application.port.in.WorkList;
import de.paladinsinn.torg.cen.application.port.in.WorkListTab;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleLanguage;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.web.CenFrames;
import de.paladinsinn.torg.cen.web.CoreEarthDates;
import de.paladinsinn.torg.cen.web.ListPager;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.core.content.image.web.ImageFieldView;
import de.paladinsinn.torg.core.content.markdown.MarkdownEditorView;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Turns the views of the editor use cases into the models of the editor templates (ADR-065).
 */
@Component
@RequiredArgsConstructor
public class EditorViews {
    /** The largest number of matches of the DCIS link picker. */
    static final int MAX_LINKS = 20;
    /** The presets of the frame of an image; the pages show title images in 16:9. */
    private static final List<String> ASPECTS = List.of("16:9", "4:3", "1:1");
    private static final int TEASER_ROWS = 5;
    private static final int TEXT_ROWS = 18;
    /** The choice of a translation into every other language. */
    static final String ALL_LANGUAGES = "all";

    private final ArticleEditorQuery articles;
    private final EditorImages images;
    private final UserTime time;
    private ArticleAssistant assistant;

    /**
     * @param ai the AI assistance of the editors (ADR-071); the page shows no AI function without it.
     */
    @Autowired(required = false)
    void setAssistant(final ArticleAssistant ai) {
        this.assistant = ai;
    }

    /**
     * @return the AI assistance if the AI service is configured.
     */
    Optional<ArticleAssistant> assistant() {
        return Optional.ofNullable(assistant).filter(ArticleAssistant::isAvailable);
    }

    /**
     * What a rendering of the editing page shows besides the stored article.
     *
     * @param form      the content of the form.
     * @param errors    the errors of the form.
     * @param result    whether the page shows toasts about an action.
     * @param conflict  whether the article changed concurrently, so the page shows the stored text beside the form.
     * @param deletion  whether the page asks before it deletes the text in the language of the form.
     * @param linkQuery the searched name of a DCIS object without JavaScript, or {@code null}.
     * @param codexLink the input of a Torg Codex link.
     * @param proposals the translations of an AI service that wait for the decision of the editor (ADR-071).
     * @param formulationAsked whether the page asks before a formulation replaces unsaved text (ADR-071).
     * @param proposalErrors   the errors of the proposals by the key of the proposal.
     */
    record Rendering(ArticleForm form, List<FieldError> errors, boolean result, boolean conflict, boolean deletion,
                     String linkQuery, CodexLink codexLink, List<TranslationProposal> proposals,
                     boolean formulationAsked, Map<String, String> proposalErrors) {
        Rendering {
            proposals = List.copyOf(proposals);
            proposalErrors = Map.copyOf(proposalErrors);
        }

        static Rendering of(final ArticleForm form, final List<FieldError> errors) {
            return links(form, errors, null, CodexLink.EMPTY);
        }

        static Rendering deletion(final ArticleForm form) {
            return new Rendering(form, List.of(), false, false, true, null, CodexLink.EMPTY, List.of(), false, Map.of());
        }

        static Rendering conflict(final ArticleForm form) {
            return new Rendering(form, List.of(), false, true, false, null, CodexLink.EMPTY, List.of(), false, Map.of());
        }

        static Rendering links(final ArticleForm form, final List<FieldError> errors, final String linkQuery,
                               final CodexLink codexLink) {
            return new Rendering(form, errors, false, false, false, linkQuery, codexLink, List.of(), false, Map.of());
        }

        static Rendering formulation(final ArticleForm form) {
            return new Rendering(form, List.of(), false, false, false, null, CodexLink.EMPTY, List.of(), true,
                    Map.of());
        }

        Rendering withProposals(final List<TranslationProposal> shown, final Map<String, String> problems) {
            return new Rendering(form, errors, result, conflict, deletion, linkQuery, codexLink, shown,
                    formulationAsked, problems);
        }

        Rendering withResult(final boolean shown) {
            return new Rendering(form, errors, shown, conflict, deletion, linkQuery, codexLink, proposals,
                    formulationAsked, proposalErrors);
        }
    }

    /**
     * @param frame    the page frame.
     * @param factions the factions of the editor.
     * @param query    the shown tab, its filter, and its page.
     * @param found    the page of the work list.
     * @param pager    the pager.
     * @return the model of the work list.
     */
    WorkListPage workList(final EditorFrame frame, final List<String> factions, final WorkListQuery query,
                          final WorkList found, final ListPager pager) {
        MessageLocalizer t = frame.page().t();
        List<WorkListPage.Tab> tabs = Arrays.stream(WorkListTab.values()).map(tab -> new WorkListPage.Tab(
                query.inTab(tab).url(frame.page().ctx() + EditorWorkListController.PATH),
                t.text("editor.tab." + tab.value()) + " (" + found.count(tab.states()) + ")",
                tab == query.tab())).toList();
        List<WorkListPage.Choice> factionChoices = factions.stream().map(slug -> new WorkListPage.Choice(slug,
                t.label(CenFrames.FACTION, slug), slug.equals(query.faction()))).toList();
        WorkListPage.Choice all = new WorkListPage.Choice("", t.text("editor.filter.all"), false);
        List<WorkListPage.Choice> states = Stream.concat(Stream.of(all), Arrays.stream(ArticleState.values())
                .filter(query.tab().states()::contains)
                .map(state -> new WorkListPage.Choice(state.name(), t.text("editor.state." + state.name()),
                        state == query.state()))).toList();
        List<WorkListPage.Choice> kinds = Stream.concat(Stream.of(all), Arrays.stream(SourceKind.values())
                .map(kind -> new WorkListPage.Choice(kind.area(), t.text("kind." + kind.area()),
                        kind == query.kind()))).toList();
        Map<String, String> kept = query.all();
        kept.keySet().retainAll(Set.of(WorkListQuery.TAB, PageSize.PARAMETER));
        return new WorkListPage(frame, tabs, query.tab() == WorkListTab.PUBLISHED, factionChoices, states, kinds,
                query.notice(), kept, query.all(), frame.page().ctx() + EditorDeletionController.PATH,
                t.text("editor.work-list.count", found.total()),
                found.articles().stream().map(article -> entry(frame, query, article)).toList(), pager);
    }

    private WorkListPage.Entry entry(final EditorFrame frame, final WorkListQuery query,
                                     final EditorArticleSummary article) {
        MessageLocalizer t = frame.page().t();
        String expiry = null;
        if (article.expires() != null) {
            expiry = t.text("editor.expires", time.date(article.expires()));
        } else if (article.state() == ArticleState.DRAFT) {
            expiry = t.text("editor.never-expires");
        }
        return new WorkListPage.Entry(article.id().toString(), frame.page().ctx() + EditorArticleController.path(article.id()),
                query.url(frame.page().ctx() + EditorDeletionController.PATH) + "&" + EditorDeletionController.ARTICLE + "="
                        + article.id(), title(t, article),
                t.text("editor.state." + article.state().name()), t.text("kind." + article.kind().area()), CoreEarthDates.label(time, article.ced()),
                date(article.happened()),
                time.dateTime(article.modified()),
                article.languages().stream().map(language -> t.languageName(Locale.forLanguageTag(language)))
                        .collect(Collectors.joining(", ")),
                expiry, notice(t, article.notice()));
    }

    private static String warning(final MessageLocalizer t, final int articles, final long published) {
        return articles == 1 ? t.text("editor.delete.published.one") : t.text("editor.delete.published.many", published);
    }

    private static String title(final MessageLocalizer t, final EditorArticleSummary article) {
        return article.title().isBlank() ? t.text("editor.untitled") : article.title();
    }

    /**
     * @param frame   the page frame.
     * @param query   the parameters of the work list.
     * @param found   the articles.
     * @param missing the number of selected articles that are gone.
     * @return the model of the question before a deletion.
     */
    DeleteArticlesPage deletion(final EditorFrame frame, final WorkListQuery query,
                                final List<EditorArticleSummary> found, final int missing) {
        MessageLocalizer t = frame.page().t();
        String ctx = frame.page().ctx();
        long published = found.stream().filter(article -> article.state() == ArticleState.RELEASED).count();
        return new DeleteArticlesPage(frame, ctx + EditorDeletionController.CONFIRM, query.all(),
                query.url(ctx + EditorWorkListController.PATH),
                published == 0 ? null : warning(t, found.size(), published),
                missing == 0 ? null : t.text("editor.delete.missing", missing),
                found.stream().map(article -> new DeleteArticlesPage.Entry(new SelectedArticle(article.id(),
                        new SeenArticle(article.state(), article.notice())).value(), title(t, article),
                        t.text("kind." + article.kind().area()), t.text("editor.state." + article.state().name()),
                        notice(t, article.notice()))).toList());
    }

    private static String notice(final MessageLocalizer t, final SourceNotice notice) {
        return notice == null ? null : t.text("editor.notice." + notice.name());
    }

    private String date(final Instant value) {
        return value == null ? null : time.date(value);
    }

    /**
     * @param view the article.
     * @return the title of the article in the work list, or a text for an article without title.
     */
    static String heading(final MessageLocalizer t, final EditorArticleView view) {
        return view.article().variantFor(ArticleLanguage.DEFAULT).map(resolved -> resolved.variant().title())
                .filter(title -> !title.isBlank()).orElseGet(() -> t.text("editor.untitled"));
    }

    /**
     * @param caller    the editor.
     * @param frame     the page frame.
     * @param view      the stored article.
     * @param rendering what the page shows besides the stored article.
     * @param imageUrl  the typed address of a new image that is not added yet; empty for none.
     * @return the model of the editing page.
     */
    EditArticlePage article(final EditorCaller caller, final EditorFrame frame, final EditorArticleView view,
                            final Rendering rendering, final String imageUrl) {
        MessageLocalizer t = frame.page().t();
        String ctx = frame.page().ctx();
        Article article = view.article();
        ArticleForm form = rendering.form();
        String path = ctx + EditorArticleController.path(article.id());
        ArticleState state = article.state();
        boolean released = state == ArticleState.RELEASED;
        List<EditArticlePage.ImageItem> items = new ArrayList<>();
        for (UUID image : article.images()) {
            items.add(image(t, ctx, article, image, items.size() + 1, state, form));
        }
        ArticleVariant stored = article.variants().get(form.language());
        ArticleVariant english = article.variants().get(ArticleLanguage.DEFAULT);
        EditArticlePage.StoredText other = rendering.conflict() && stored != null && !form.hasTextOf(stored)
                ? storedText(stored) : null;
        return new EditArticlePage(frame, path, heading(t, view), t.text("editor.state-hint." + state.name()),
                new EditArticlePage.Actions(!released, released),
                released ? ctx + "/news/" + article.id() + "?" + CenFrames.FACTION + "=" + article.faction() : null,
                notice(t, article.notice()), SeenArticle.of(article), rendering.result(), rendering.errors(),
                languages(t, ctx, path, article, form),
                form, !form.matches(article) || images.anyChanged(form.framings()),
                teaser(t, form, rendering.errors()), text(t, form, rendering.errors()), items,
                newImage(t, imageUrl, rendering.errors()),
                rendering.linkQuery() == null ? null : links(t, caller, rendering.linkQuery()),
                Objects.toString(rendering.linkQuery(), ""), rendering.codexLink(),
                rendering.conflict() ? conflict(t, rendering, other != null) : null, other,
                ArticleLanguage.DEFAULT.equals(form.language()) || english == null ? null : storedText(english),
                deletion(t, stored, rendering.deletion()), facts(t, view), assist(t, caller, article, rendering));
    }

    /** The AI functions of the page and the switch of the AI label (ADR-071). */
    private EditArticlePage.Assist assist(final MessageLocalizer t, final EditorCaller caller, final Article article,
                                          final Rendering rendering) {
        ArticleForm form = rendering.form();
        Optional<ArticleAssistant> ai = assistant();
        Optional<ArticleAssistant.FormulationData> data = ai.filter(found ->
                ArticleLanguage.DEFAULT.equals(form.language())).flatMap(found -> found.formulationData(caller,
                article.id()));
        List<EditArticlePage.Choice> targets = new ArrayList<>();
        if (ai.isPresent()) {
            Arrays.stream(ArticleLanguage.values()).map(ArticleLanguage::code)
                    .filter(code -> !code.equals(form.language()))
                    .forEach(code -> targets.add(new EditArticlePage.Choice(code,
                            t.languageName(Locale.forLanguageTag(code)))));
            targets.add(new EditArticlePage.Choice(ALL_LANGUAGES, t.text("editor.ai.translate.all")));
        }
        List<EditArticlePage.Proposal> proposals = rendering.proposals().stream().map(proposal -> {
            ArticleVariant target = article.variants().get(proposal.language());
            String existing = target == null ? "" : target.field(proposal.field());
            return new EditArticlePage.Proposal("f-" + proposal.name(), proposal.name(), proposal.language(),
                    t.text("editor.ai.proposal.label", t.languageName(Locale.forLanguageTag(proposal.language())),
                            t.text("editor.ai.field." + proposal.field().code())),
                    proposal.text(), existing.isBlank() || existing.equals(proposal.text()) ? null : existing,
                    proposal.replaceName(), proposal.key(), rendering.proposalErrors().get(proposal.key()));
        }).toList();
        return new EditArticlePage.Assist(ai.isPresent(), data.isPresent(),
                data.map(ArticleAssistant.FormulationData::text).orElse(null),
                data.filter(found -> found.omitted() > 0)
                        .map(found -> t.text("editor.ai.formulate.omitted", found.omitted())).orElse(null),
                rendering.formulationAsked(), targets, proposals, form.aiAssisted(),
                article.isAiAssisted() || form.aiAssisted(), !article.aiLabelHidden());
    }

    /** What a concurrent change means: a request with a result stored a part of its changes before. */
    private static String conflict(final MessageLocalizer t, final Rendering rendering, final boolean otherText) {
        if (rendering.result()) {
            return t.text("editor.conflict.partly");
        }
        return t.text(otherText ? "editor.conflict.text" : "editor.conflict.same-text");
    }

    /** The deletion of the stored text in the language of the form; {@code null} if there is none. */
    private static EditArticlePage.Deletion deletion(final MessageLocalizer t, final ArticleVariant stored,
                                                     final boolean asked) {
        if (stored == null) {
            return null;
        }
        String language = t.languageName(Locale.forLanguageTag(stored.language()));
        return new EditArticlePage.Deletion(t.text("editor.delete-variant.question", language), asked);
    }

    private static EditArticlePage.StoredText storedText(final ArticleVariant variant) {
        return new EditArticlePage.StoredText(variant.language(), variant.title(), variant.teaser(), variant.text());
    }

    private static List<EditArticlePage.LanguageTab> languages(final MessageLocalizer t, final String ctx,
                                                               final String path, final Article article,
                                                               final ArticleForm form) {
        return Arrays.stream(ArticleLanguage.values()).map(language -> {
            ArticleVariant variant = article.variants().get(language.code());
            String status = "editor.language.complete";
            if (variant == null) {
                status = "editor.language.missing";
            } else if (!variant.isComplete()) {
                status = "editor.language.incomplete";
            }
            return new EditArticlePage.LanguageTab(path + "?language=" + language.code(), language.code(),
                    t.languageName(Locale.forLanguageTag(language.code())), CenFrames.flagUrl(ctx, language.code()),
                    t.text(status), language.code().equals(form.language()));
        }).toList();
    }

    private static String error(final List<FieldError> errors, final String field) {
        return errors.stream().filter(error -> error.field().equals(field)).map(FieldError::text).findFirst()
                .orElse(null);
    }

    private static MarkdownEditorView teaser(final MessageLocalizer t, final ArticleForm form,
                                             final List<FieldError> errors) {
        return MarkdownEditorView.builder().id(FieldError.TEASER).name("teaser").label(t.text("editor.field.teaser"))
                .note(t.text("editor.required")).value(form.teaser()).language(form.language()).rows(TEASER_ROWS)
                .hint(t.text("editor.field.teaser.hint")).error(error(errors, FieldError.TEASER)).build();
    }

    private static MarkdownEditorView text(final MessageLocalizer t, final ArticleForm form,
                                           final List<FieldError> errors) {
        return MarkdownEditorView.builder().id(FieldError.TEXT_ID).name("text").label(t.text("editor.field.text"))
                .note(t.text("editor.required")).value(form.text()).language(form.language()).rows(TEXT_ROWS)
                .hint(t.text("editor.field.text.hint")).error(error(errors, FieldError.TEXT_ID)).build();
    }

    /**
     * @param t       the texts of the page.
     * @param ctx     the context path.
     * @param article the article.
     * @param image   the image.
     * @param number  the number of the image on the page.
     * @param state   the state of the article after the change; the script gives it to the form.
     * @param form    the form with the title image and the unsaved framings; {@code null} for a dropped image.
     * @return the model of the image.
     */
    EditArticlePage.ImageItem image(final MessageLocalizer t, final String ctx, final Article article,
                                    final UUID image, final int number, final ArticleState state,
                                    final ArticleForm form) {
        Map<UUID, ImageFraming> unsaved = form == null ? Map.of() : form.framings();
        ImageFieldView field = ImageFieldView.builder().id("f-image-" + number)
                .framingName(ArticleForm.FRAMING + image).aspectRatios(ASPECTS)
                .framing(unsaved.containsKey(image) ? unsaved.get(image) : images.framing(image))
                .src(ctx + ImageUrls.urlOf(image)).alt(t.text("editor.image.name", number))
                .previewClass("cen-image-preview").build();
        return new EditArticlePage.ImageItem(t, image.toString(), number, state,
                form != null && image.equals(form.titleImage()),
                ctx + EditorArticleController.path(article.id()), field);
    }

    private ImageFieldView newImage(final MessageLocalizer t, final String url, final List<FieldError> errors) {
        return ImageFieldView.builder().id(FieldError.NEW_IMAGE).fileName(EditorImages.FILE)
                .urlName(images.urlImport() ? EditorImages.URL : null).url(url).urlDrop(true)
                .framingName(EditorImages.NEW_FRAMING).aspectRatios(ASPECTS)
                .uploadLabel(t.text("editor.image.upload")).uploadHint(t.text("editor.image.upload.hint"))
                .urlLabel(t.text("editor.image.url")).urlHint(t.text("editor.image.url.hint"))
                .previewClass("cen-image-preview").error(error(errors, FieldError.NEW_IMAGE_FILE))
                .urlError(error(errors, FieldError.NEW_IMAGE_URL)).build();
    }

    /**
     * @param t      the texts of the page.
     * @param caller the editor.
     * @param query  a part of the name.
     * @return the matches of the DCIS link picker.
     */
    LinkResults links(final MessageLocalizer t, final EditorCaller caller, final String query) {
        List<LinkResults.Option> options = articles.dcisLinks(caller, query, MAX_LINKS).stream()
                .map(option -> new LinkResults.Option(t.text("kind." + option.kind().area()), option.name(),
                        t.text("editor.link.insert", option.name()), MarkdownLinks.link(option.name(), option.url())))
                .toList();
        String count = options.size() < MAX_LINKS ? t.text("editor.link.count", options.size())
                : t.text("editor.link.count-limited", MAX_LINKS);
        return new LinkResults(count, options);
    }

    private EditArticlePage.SourceFacts facts(final MessageLocalizer t, final EditorArticleView view) {
        List<EditArticlePage.Fact> facts = new ArrayList<>();
        fact(facts, t, "kind", t.text("kind." + view.article().source().kind().area()));
        SourceObject source = view.source();
        if (source == null) {
            return new EditArticlePage.SourceFacts(facts, null, null, view.dcisUrl(), null, List.of());
        }
        fact(facts, t, "name", source.name());
        fact(facts, t, "consent", source.newsConsent() == null ? null
                : t.text(source.isUsable() ? "editor.source.consent.yes" : "editor.source.consent.no"));
        fact(facts, t, "ced", CoreEarthDates.label(time, source.ced()));
        fact(facts, t, "happened", date(source.happened()));
        fact(facts, t, "outcome", source.outcome());
        fact(facts, t, "xp", source.xp() == null ? null : source.xp().toString());
        fact(facts, t, "rated", date(source.rated()));
        fact(facts, t, "factions", source.factions().stream().sorted()
                .map(slug -> t.label(CenFrames.FACTION, slug)).collect(Collectors.joining(", ")));
        fact(facts, t, "deleted", date(source.deleted()));
        List<EditArticlePage.Member> team = view.team().stream().map(member -> new EditArticlePage.Member(
                Objects.toString(member.name(), t.text("editor.source.team.unknown")), member.dcisUrl(),
                member.outcome(), member.description(),
                t.text(member.aiConsent() ? "editor.source.team.ai-yes" : "editor.source.team.ai-no"))).toList();
        return new EditArticlePage.SourceFacts(facts, source.summary(), source.longText(), view.dcisUrl(),
                source.imageUrl(), team);
    }

    private static void fact(final List<EditArticlePage.Fact> facts, final MessageLocalizer t, final String key,
                             final String value) {
        if (value != null && !value.isBlank()) {
            facts.add(new EditArticlePage.Fact(t.text("editor.source." + key), value));
        }
    }
}
