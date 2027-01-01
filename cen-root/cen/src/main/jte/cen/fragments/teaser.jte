<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A teaser of the main page or of a category page as a tile or as an entry of a list (ADR-065): the title image if there is one, the kind, the Core Earth Date, and the release date, the
     headline as link to the detail page, and the teaser text. The title image shows the region of its focal point or frame (ADR-042) and has the
     alternative text of the variant, which is empty for a decorative image. The image, the headline, and the text carry
     the language of the shown variant (WCAG 3.1.2); the note of another language is in the language of the page. The
     teaser text is sanitised HTML of the Markdown pipeline of torg-content (constitution VI).

     The headline is the only link of the tile to the detail page; the style sheet stretches it over the image and the
     free area. The teaser text lies above it, so its own links work and its text can be selected. A variant with AI
     output shows the EU icon beside the headline, above that link, so nothing covers it (ADR-071).

     t        the texts of the page.
     teaser   the teaser.
     variant  the CSS class of the kind of teaser: cen-teaser-row, cen-teaser-lead, cen-teaser-compact, or cen-teaser-entry.
     media    whether the title image is shown; an entry of a list has none. --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param de.paladinsinn.torg.cen.web.TeaserView teaser
@param String variant = "cen-teaser-compact"
@param boolean media = true

<article class="cen-teaser ${variant}">
    @if(media && teaser.image() != null)
        <div class="cen-teaser-media" lang="${teaser.language()}">
            @template.torg.images.framedImage(rendition = teaser.image().rendition(), src = teaser.image().src(),
                alt = teaser.image().alt(), boxClass = "cen-teaser-image")
        </div>
    @endif
    <div class="cen-teaser-body">
        <p class="cen-teaser-meta">
            <span class="cen-kind">${teaser.kind()}</span>
            @template.cen.fragments.dates(t = t, ced = teaser.ced(), cedIso = teaser.cedIso(), date = teaser.date(), dateIso = teaser.dateIso())
            @if(teaser.otherLanguage() != null)
                <span class="cen-other-language">${teaser.otherLanguage()}</span>
            @endif
        </p>
        <div class="cen-teaser-heading">
            <h3 class="cen-teaser-title" lang="${teaser.language()}"><a href="${teaser.href()}">${teaser.title()}</a></h3>
            @if(teaser.aiLabel() != null)
                <img class="cen-ai-badge" src="${teaser.aiLabel().src()}" alt="${teaser.aiLabel().alt()}" title="${teaser.aiLabel().alt()}" width="32" height="32">
            @endif
        </div>
        <div class="cen-teaser-text" lang="${teaser.language()}">$unsafe{teaser.html()}</div>
    </div>
</article>
