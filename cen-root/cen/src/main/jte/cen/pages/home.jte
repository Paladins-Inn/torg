<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The main page of a faction (ADR-065), from top to bottom: the news ticker, the row of the earlier decision points,
     each in a third of the width, the latest decision point as lead article across the full width, and the sections
     one below the other, each with a grid of tiles. The row and the grids are lists. The heading order is h1 (the page heading, visually hidden, because the banner shows the site and the
     faction), h2 for each region, and h3 for each teaser. The teaser texts are sanitised HTML (constitution VI). --%>
@param de.paladinsinn.torg.cen.web.HomePage page

!{var t = page.frame().t();}
@template.cen.layout.page(frame = page.frame(), content = @`
    <h1 class="visually-hidden">${page.heading()}</h1>

    @if(!page.ticker().isEmpty())
        @template.cen.fragments.ticker(t = t, entries = page.ticker(), seconds = page.tickerSeconds())
    @endif

    @if(!page.decisionPoints().isEmpty())
        <section class="cen-row-section" aria-labelledby="cen-earlier-heading">
            <h2 id="cen-earlier-heading" class="visually-hidden">${t.text("home.decision-points")}</h2>
            <ul class="cen-row">
                @for(var teaser : page.decisionPoints())
                    <li>@template.cen.fragments.teaser(teaser = teaser, variant = "cen-teaser-row")</li>
                @endfor
            </ul>
        </section>
    @endif

    @if(page.lead() != null)
        <section class="cen-lead" aria-labelledby="cen-lead-heading">
            <h2 id="cen-lead-heading" class="visually-hidden">${t.text("home.lead")}</h2>
            @template.cen.fragments.teaser(teaser = page.lead(), variant = "cen-teaser-lead")
        </section>
    @else
        <p class="cen-empty">${t.text("home.empty")}</p>
    @endif

    @if(!page.sections().isEmpty())
        <div class="cen-sections">
            @for(var section : page.sections())
                <section class="cen-section" aria-labelledby="cen-section-${section.area()}">
                    <h2 id="cen-section-${section.area()}" class="cen-section-title">${section.title()}</h2>
                    <ul class="cen-tiles">
                        @for(var teaser : section.teasers())
                            <li>@template.cen.fragments.teaser(teaser = teaser)</li>
                        @endfor
                    </ul>
                </section>
            @endfor
        </div>
    @endif
`, scripts = @`<script src="${page.frame().ctx()}/js/cen-ticker.js" defer></script>`)
