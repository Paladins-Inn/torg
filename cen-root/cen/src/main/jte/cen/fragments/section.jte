<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- An area of the main page (ADR-065): the heading, the list of the tiles, and the links to further articles, whose texts
     name their kind. An area without tiles is not shown.

     t        the texts of the page.
     section  the area.
     list     the CSS class of the list: cen-tiles for up to four columns, or cen-row for thirds of the width.
     variant  the CSS class of the tiles, see teaser.jte. --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param de.paladinsinn.torg.cen.web.SectionView section
@param String list = "cen-tiles"
@param String variant = "cen-teaser-compact"

@if(!section.teasers().isEmpty())
    <section class="cen-section" aria-labelledby="cen-section-${section.area()}">
        <h2 id="cen-section-${section.area()}" class="cen-section-title">${section.title()}</h2>
        <ul class="${list}">
            @for(var teaser : section.teasers())
                <li>@template.cen.fragments.teaser(t = t, teaser = teaser, variant = variant)</li>
            @endfor
        </ul>
        @if(!section.more().isEmpty())
            <p class="cen-more">
                @for(var more : section.more())
                    <a href="${more.href()}">${more.label()}</a>
                @endfor
            </p>
        @endif
    </section>
@endif
