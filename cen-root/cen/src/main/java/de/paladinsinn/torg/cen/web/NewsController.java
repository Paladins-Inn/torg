/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.NewsQuery;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * The main page of a faction and the detail page of an article (ADR-065). The main page takes the faction from the
 * query parameter {@code faction}, and {@code delphi-council} without it; an unknown faction answers 404. The pages
 * need no session.
 */
@Controller
public class NewsController {
    /** The template of the main page. */
    static final String HOME_TEMPLATE = "cen/pages/home";
    /** The template of the detail page. */
    static final String ARTICLE_TEMPLATE = "cen/pages/article";

    private final NewsQuery news;
    private final CenFrames frames;
    private final NewsViews views;

    /**
     * @param news   the public pages.
     * @param frames the page frames.
     * @param views  the models of the templates.
     */
    public NewsController(final NewsQuery news, final CenFrames frames, final NewsViews views) {
        this.news = Objects.requireNonNull(news, "news");
        this.frames = Objects.requireNonNull(frames, "frames");
        this.views = Objects.requireNonNull(views, "views");
    }

    /**
     * @param faction the slug of the faction, or {@code null} for {@code delphi-council}.
     * @param locale  the language of the reader.
     * @param request the request.
     * @param model   the model.
     * @return the template of the main page.
     */
    @GetMapping("/")
    public String home(@RequestParam(name = CenFrames.FACTION, required = false) final String faction,
                       final Locale locale, final HttpServletRequest request, final Model model) {
        String slug = faction == null ? FactionCatalogue.DEFAULT : faction;
        var page = news.mainPage(slug, locale.getLanguage())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var frame = frames.frame(request, locale, null, slug, true);
        model.addAttribute("page", views.home(frame.withTitle(frame.t().label(CenFrames.FACTION, slug)), page));
        return HOME_TEMPLATE;
    }

    /**
     * The detail page of a released article. A missing, unreleased, or not readable article answers 404.
     *
     * @param id      the id of the article.
     * @param faction the faction of the page, or {@code null} for the faction of the article.
     * @param locale  the language of the reader.
     * @param request the request.
     * @param model   the model.
     * @return the template of the detail page.
     */
    @GetMapping("/news/{id}")
    public String article(@PathVariable("id") final UUID id,
                          @RequestParam(name = CenFrames.FACTION, required = false) final String faction,
                          final Locale locale, final HttpServletRequest request, final Model model) {
        var article = news.article(id, faction, locale.getLanguage())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var frame = frames.frame(request, locale, article.title(), article.faction(), false);
        model.addAttribute("page", views.article(frame, article));
        return ARTICLE_TEMPLATE;
    }
}
