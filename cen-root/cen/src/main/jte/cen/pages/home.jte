<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The main page of a faction (ADR-065), from top to bottom: the news ticker, the rumours, the lead article across the full
     width, the latest decision points, each in a third of the width, the latest missions and reports, and a link to the
     briefings. The tiles of an area are a list. The heading order is h1 (the page heading, visually hidden, because the
     banner shows the site and the faction), h2 for each area, and h3 for each teaser. The teaser texts are sanitised HTML
     (constitution VI). --%>
@param de.paladinsinn.torg.cen.web.HomePage page

!{var t = page.frame().t();}
@template.cen.layout.page(frame = page.frame(), content = @`
    <h1 class="visually-hidden">${page.heading()}</h1>

    @if(!page.ticker().isEmpty())
        @template.cen.fragments.ticker(t = t, entries = page.ticker(), seconds = page.tickerSeconds())
    @endif

    @if(page.lead() == null)
        <p class="cen-empty">${t.text("home.empty")}</p>
    @else
        <div class="cen-sections">
            @template.cen.fragments.section(t = t, section = page.notes())
            <section class="cen-lead" aria-labelledby="cen-lead-heading">
                <h2 id="cen-lead-heading" class="visually-hidden">${t.text("home.lead")}</h2>
                @template.cen.fragments.teaser(t = t, teaser = page.lead(), variant = "cen-teaser-lead")
            </section>
            @template.cen.fragments.section(t = t, section = page.decisionPoints(), list = "cen-row", variant = "cen-teaser-row")
            @template.cen.fragments.section(t = t, section = page.activities())
            @if(page.briefings() != null)
                <p class="cen-briefings"><a href="${page.briefings()}">${t.text("home.briefings")}</a></p>
            @endif
        </div>
    @endif
`, scripts = @`<script src="${page.frame().ctx()}/js/cen-ticker.js" defer></script>`)
