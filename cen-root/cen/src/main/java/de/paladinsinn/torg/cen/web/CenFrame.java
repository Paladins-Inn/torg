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
 * @param t         the texts in the language of the page.
 * @param ctx       the context path, for example {@code ""}.
 * @param title     the title of the page, without the name of the site.
 * @param faction   the slug of the faction whose design the page uses.
 * @param factions  the faction navigation.
 * @param languages the language bar.
 * @param bar       the bar of the system information (ADR-059), or {@code null} without a message to show.
 * @param account   the entries of the banner for a signed-in editor or administrator, or {@code null}.
 */
public record CenFrame(MessageLocalizer t, String ctx, String title, String faction, List<FactionLink> factions,
                       List<LanguageLink> languages, SystemInformationBarView bar, AccountMenu account) {
    /** The prefix of the CSS class that selects the design tokens of a faction. */
    public static final String THEME_PREFIX = "cen-faction-";

    /**
     * Copies the lists.
     */
    public CenFrame {
        factions = List.copyOf(factions);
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
        return new CenFrame(t, ctx, newTitle, faction, factions, languages, bar, account);
    }

    /**
     * @return the main page of the faction of the page, the target of the site name.
     */
    public String homeUrl() {
        return ctx + "/?faction=" + faction;
    }
}
