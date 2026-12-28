/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBarView;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;

import java.util.List;

/**
 * The model of the page frame {@code cen/layout/page.jte} (ADR-065): what the banner, the navigation, and the footer of
 * every page need. The public pages and the editor pages share it.
 *
 * @param t          the texts in the language of the page.
 * @param ctx        the context path, for example {@code ""}.
 * @param title      the title of the page, without the name of the site.
 * @param faction    the slug of the faction whose design the page uses.
 * @param categories the category navigation.
 * @param languages  the language bar.
 * @param bar        the bar of the system information (ADR-059), or {@code null} without a message to show.
 * @param account    the entries of the banner for a signed-in user, or {@code null}.
 * @param statusUrl  the page with the state of the system, or {@code null} without one.
 */
public record CenFrame(MessageLocalizer t, String ctx, String title, String faction, List<CategoryLink> categories,
                       List<LanguageLink> languages, SystemInformationBarView bar, AccountMenu account,
                       String statusUrl) {
    /** The prefix of the CSS class that selects the design tokens of a faction. */
    public static final String THEME_PREFIX = "cen-faction-";
    /** The path of the category pages; the area of the kind follows. */
    public static final String CATEGORY_PATH = "/category/";

    /**
     * Copies the lists.
     */
    public CenFrame {
        categories = List.copyOf(categories);
        languages = List.copyOf(languages);
    }

    /**
     * @return the CSS class of the design tokens of the faction, for example {@code cen-faction-delphi-council}.
     */
    public String themeClass() {
        return THEME_PREFIX + faction;
    }

    /**
     * @param newTitle the title of the page.
     * @return the frame with the title.
     */
    public CenFrame withTitle(final String newTitle) {
        return new CenFrame(t, ctx, newTitle, faction, categories, languages, bar, account, statusUrl);
    }

    /**
     * @param area the area of a kind, for example {@code mission}.
     * @return the frame of the page of this category: its name as title and its marked link, if the navigation has one.
     */
    public CenFrame withCategory(final String area) {
        return new CenFrame(t, ctx, t.text(CenFrames.SECTION + area), faction, categories.stream()
                .map(link -> new CategoryLink(link.area(), link.label(), link.href(), link.area().equals(area)))
                .toList(), languages, bar, account, statusUrl);
    }

    /**
     * @return the main page of the faction of the page, the target of the site name.
     */
    public String homeUrl() {
        return ctx + "/?faction=" + faction;
    }

    /**
     * @param area the area of a kind, for example {@code mission}.
     * @return the category page of the faction of the page.
     */
    public String categoryUrl(final String area) {
        return categoryUrl(ctx, area, faction);
    }

    static String categoryUrl(final String ctx, final String area, final String faction) {
        return ctx + CATEGORY_PATH + area + "?faction=" + faction;
    }
}
