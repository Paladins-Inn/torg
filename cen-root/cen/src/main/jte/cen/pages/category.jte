<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A category page (ADR-065): the released articles of one kind as tiles, as a list, or as a calendar. The switch between
     the views and all navigation are plain links, so the page works without JavaScript. The heading order is h1 (the
     category), h2 for the articles or the month, and h3 for each teaser. --%>
@param de.paladinsinn.torg.cen.web.CategoryPage page

!{var t = page.frame().t();}
@template.cen.layout.page(frame = page.frame(), content = @`
    <div class="cen-category-header">
        <h1 class="cen-page-title">${page.frame().title()}</h1>
        <nav aria-label="${t.text("view.label")}">
            <ul class="cen-view-list">
                @for(var view : page.views())
                    <li><a class="cen-view-link" href="${view.href()}" aria-current="${view.current() ? "true" : null}"><i class="bi ${view.icon()}" aria-hidden="true"></i> ${view.label()}</a></li>
                @endfor
            </ul>
        </nav>
    </div>
    @if(page.calendar() != null)
        @template.cen.fragments.calendar(t = t, calendar = page.calendar())
    @elseif(page.teasers().isEmpty())
        <p class="cen-empty">${t.text("category.empty")}</p>
    @else
        !{var list = page.layout() == de.paladinsinn.torg.cen.web.CategoryLayout.LIST;}
        <h2 class="visually-hidden">${t.text("category.articles")}</h2>
        <ul class="${list ? "cen-entries" : "cen-tiles"}">
            @for(var teaser : page.teasers())
                <li>@template.cen.fragments.teaser(t = t, teaser = teaser, variant = list ? "cen-teaser-entry" : "cen-teaser-compact", media = !list)</li>
            @endfor
        </ul>
        @template.cen.fragments.pager(t = t, paging = page.paging())
    @endif
`)
