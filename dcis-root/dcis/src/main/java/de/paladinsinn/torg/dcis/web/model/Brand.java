/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;

/**
 * The brand of the page: the system name, the logo, and the favicon of the selected faction (ADR-043). The name is
 * always shown as text; the logo is decorative. The logo of the faction comes before the logo of its cosm; the favicon
 * of the faction comes before the logo of its cosm (ADR-042). The image URLs of the faction contain the id of the
 * image, which changes with every new image, so the browser loads a new favicon at once and never shows a cached old
 * one.
 *
 * @param name     the system name: the one of the faction, else the default name.
 * @param logoUrl  the URL of the logo, {@code null} for none.
 * @param cosm     the slug of the cosm of the faction if the theme has colours for it, else {@code null}.
 * @param iconUrl  the URL of the favicon, {@code null} for none.
 * @param iconType the media type of the favicon, {@code null} for none.
 */
public record Brand(String name, String logoUrl, String cosm, String iconUrl, String iconType) {
    private static final String THEME = "dcis-theme";
    private static final String COSM_ICON_TYPE = "image/webp";
    private static final String FAVICON_TYPE = "image/png";

    /**
     * A brand whose favicon is its logo, a cosm logo.
     *
     * @param name    the system name.
     * @param logoUrl the URL of the cosm logo, {@code null} for none.
     * @param cosm    the slug of the cosm, {@code null} for none.
     */
    // Explicit constructor: it is a record overload that derives the favicon from the cosm logo.
    public Brand(final String name, final String logoUrl, final String cosm) {
        this(name, logoUrl, cosm, logoUrl, logoUrl == null ? null : COSM_ICON_TYPE);
    }

    /**
     * @param name    the system name.
     * @param logoUrl the URL of the cosm logo, {@code null} for none.
     */
    // Explicit constructor: it is a record overload that fills the omitted component with null.
    public Brand(final String name, final String logoUrl) {
        this(name, logoUrl, null);
    }

    /**
     * @param faction     the selected faction, {@code null} if it is unknown.
     * @param defaultName the default system name.
     * @param ctx         the context path.
     * @return the brand of the faction; the default name without logo if the faction is unknown, and the cosm logo for
     * logo and favicon that the faction does not set.
     */
    public static Brand of(final Faction faction, final String defaultName, final String ctx) {
        if (faction == null) {
            return new Brand(defaultName, null, null);
        }
        String logo = CosmBadge.logoFile(faction.getCosm());
        String cosmLogo = logo == null ? null : ctx + "/themes/dcis/icons/" + logo;
        String cosm = logo == null ? null : faction.getCosm();
        String factionLogo = imageUrl(faction.getLogo(), ctx);
        String favicon = imageUrl(faction.getFavicon(), ctx);
        return new Brand(faction.displaySystemName(defaultName), factionLogo != null ? factionLogo : cosmLogo, cosm,
                favicon != null ? favicon : cosmLogo,
                favicon != null ? FAVICON_TYPE : (cosmLogo == null ? null : COSM_ICON_TYPE));
    }

    private static String imageUrl(final FactionImage image, final String ctx) {
        return image == null ? null : ctx + ImageUrls.urlOf(image.imageId());
    }

    /**
     * @return the CSS classes of the page: the theme, and the colours of the cosm if the faction has a known cosm.
     */
    public String themeClass() {
        return cosm == null ? THEME : THEME + " dcis-cosm-" + cosm;
    }
}
