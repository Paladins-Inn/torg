/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.NewsQuery;
import de.paladinsinn.torg.cen.config.CenProperties;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.content.article.ArticleLanguage;
import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBar;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Builds the {@link CenFrame} of a page (ADR-044, ADR-065): the texts of the language of the request, the category
 * navigation, and the language bar. The links of the language bar lead to the same page and keep the parameter
 * {@code faction} of a known faction; they need no JavaScript. Every page carries the bar of the system information
 * (ADR-059) and, for a signed-in user, the links to the own pages and the own profile.
 */
@Component
public class CenFrames {
    /** The query parameter of the faction of a page. */
    public static final String FACTION = "faction";
    /** The query parameter that switches the language (torg-i18n). */
    public static final String LANGUAGE = "lang";
    /** The start of the message keys with the names of the categories. */
    static final String SECTION = "section.";
    /** The categories of the navigation, in their order; the main page links the briefings. */
    private static final List<SourceKind> CATEGORIES = List.of(SourceKind.NOTE_TO_OPERATIVES,
            SourceKind.DECISION_POINT, SourceKind.MISSION, SourceKind.REPORT, SourceKind.DEBRIEF, SourceKind.OPERATIVE);
    /** The flags of torg-content (ADR-054). */
    private static final String FLAGS = "/torg/flags/";

    private final NewsQuery news;
    private final MessageLocalizer texts;
    private final SystemInformationBar bar;
    private final AccountMenus accounts;
    private final String statusUrl;

    /**
     * @param news       the public pages, the source of the factions.
     * @param texts      the texts of the UI.
     * @param bar        the bar of the system information.
     * @param accounts   the entries of the banner for a signed-in user.
     * @param properties the configuration with the URL of the status page.
     */
    public CenFrames(final NewsQuery news, final MessageLocalizer texts, final SystemInformationBar bar,
                     final AccountMenus accounts, final CenProperties properties) {
        this.news = Objects.requireNonNull(news, "news");
        this.texts = Objects.requireNonNull(texts, "texts");
        this.bar = Objects.requireNonNull(bar, "bar");
        this.accounts = Objects.requireNonNull(accounts, "accounts");
        this.statusUrl = Optional.ofNullable(properties.getStatusUrl()).filter(Predicate.not(String::isBlank))
                .orElse(null);
    }

    /**
     * @param request the request.
     * @param locale  the language of the page.
     * @param title   the title of the page.
     * @param faction the faction whose design the page uses; {@code null} for {@code delphi-council}.
     * @return the frame of the page.
     */
    public CenFrame frame(final HttpServletRequest request, final Locale locale, final String title,
                          final String faction) {
        String requested = knownOrNull(request.getParameter(FACTION));
        return build(request, locale, title, faction, request.getRequestURI(),
                requested == null ? Map.of() : Map.of(FACTION, requested));
    }

    /**
     * The frame of a page whose links of the language bar do not follow from its own address: a page that answers a form,
     * because its address takes no GET request, or a page that keeps more parameters than the faction.
     *
     * @param request the request.
     * @param locale  the language of the page.
     * @param title   the title of the page.
     * @param faction the faction whose design the page uses; {@code null} for {@code delphi-council}.
     * @param path    the page behind the links of the language bar, without the context path.
     * @param query   the query parameters of these links.
     * @return the frame of the page.
     */
    public CenFrame frame(final HttpServletRequest request, final Locale locale, final String title,
                          final String faction, final String path, final Map<String, String> query) {
        return build(request, locale, title, faction, request.getContextPath() + path, query);
    }

    private CenFrame build(final HttpServletRequest request, final Locale locale, final String title,
                           final String faction, final String address, final Map<String, String> query) {
        MessageLocalizer t = texts.forLocale(locale);
        String ctx = request.getContextPath();
        String theme = faction == null ? FactionCatalogue.DEFAULT : faction;
        String kept = query.entrySet().stream().map(entry -> entry.getKey() + "=" + encode(entry.getValue()) + "&")
                .collect(Collectors.joining());
        String base = address + "?" + kept + LANGUAGE + "=";
        String language = t.locale().getLanguage();
        List<LanguageLink> languages = t.supportedLocales().stream()
                .map(supported -> {
                    String tag = supported.getLanguage();
                    String label = t.languageName(supported);
                    boolean current = tag.equals(language);
                    return new LanguageLink(tag, label, base + tag, flagUrl(ctx, tag), current);
                })
                .toList();
        return new CenFrame(t, ctx, title, theme, categories(t, ctx, theme), languages,
                bar.forLocale(t.locale()).orElse(null), accounts.of(request, t, theme), statusUrl);
    }

    private static List<CategoryLink> categories(final MessageLocalizer t, final String ctx, final String faction) {
        return CATEGORIES.stream().map(SourceKind::area)
                .map(area -> new CategoryLink(area, t.text(SECTION + area), CenFrame.categoryUrl(ctx, area, faction),
                        false))
                .toList();
    }

    /**
     * @param ctx the context path.
     * @param tag the language code.
     * @return the URL of the flag of the language, {@code null} if there is none.
     */
    public static String flagUrl(final String ctx, final String tag) {
        String flag = new ArticleLanguage(tag, tag, false).flag();
        return flag == null ? null : ctx + FLAGS + flag;
    }

    /**
     * @param faction the slug of a faction from a request, may be {@code null}.
     * @return the slug if the faction catalogue lists it, else {@code null}.
     */
    public String knownOrNull(final String faction) {
        // Immutable lists reject contains(null), so the missing parameter is checked first.
        return faction != null && news.factions().contains(faction) ? faction : null;
    }

    private static String encode(final String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
