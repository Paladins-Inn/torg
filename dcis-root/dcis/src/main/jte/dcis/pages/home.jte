<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The home page: the article "home" if there is one (ADR-054), the rated decision points of the faction of the
     session (ADR-062), and the bulletin board of the faction of the session (ADR-043). The page is public; the links of the tiles lead to the detail pages, which need a login. --%>
@param de.paladinsinn.torg.dcis.web.model.HomeView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("home.title"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0" lang="${view.articleLanguage()}"><i class="bi bi-house me-2" aria-hidden="true"></i>${view.articleTitle() != null ? view.articleTitle() : t.text("home.heading")}</h1>
    </div>
    @if(view.articleHtml() != null)
        <article class="dcis-article dcis-home-article card border-0 shadow-sm mb-4" lang="${view.articleLanguage()}">
            <div class="card-body p-4 dcis-text">$unsafe{view.articleHtml()}</div>
        </article>
    @endif
    @if(!view.decisionPoints().isEmpty())
        <%-- The rated decision points of the faction of the session (ADR-062), below the article. --%>
        <section class="mb-4" aria-labelledby="dcis-home-decision-points">
            <h2 class="h5" id="dcis-home-decision-points"><i class="bi bi-signpost-split me-2" aria-hidden="true"></i>${t.text("home.decision-points")}</h2>
            <div class="dcis-tile-grid dcis-tile-grid-wide">
                @for(var tile : view.decisionPoints())
                    @template.dcis.fragments.decisionPointTile(tile = tile, t = t)
                @endfor
            </div>
        </section>
    @endif
    @if(!view.frame().signedIn())
        <p class="text-muted small"><i class="bi bi-info-circle me-1" aria-hidden="true"></i>${t.text("home.login-hint")}</p>
    @endif

    <section class="mb-4" aria-labelledby="dcis-home-notes">
        <h2 class="h5" id="dcis-home-notes"><i class="bi bi-envelope-paper me-2" aria-hidden="true"></i>${t.text("home.notes")}</h2>
        @if(view.notes().isEmpty())
            <p class="text-muted">${t.text("home.empty.notes")}</p>
        @else
            <div class="dcis-tile-grid">
                @for(var tile : view.notes())
                    @template.dcis.fragments.noteTile(tile = tile, t = t)
                @endfor
            </div>
        @endif
    </section>

    <section class="mb-4" aria-labelledby="dcis-home-briefings-heading">
        <h2 class="h5" id="dcis-home-briefings-heading"><i class="bi bi-megaphone me-2" aria-hidden="true"></i>${t.text("home.briefings")}</h2>
        <%-- The swapped list and calendar announce themselves through the global live region (data-announce). --%>
        <div>
            @if(view.calendar() != null)
                @template.dcis.fragments.calendarResults(view = view.calendar())
            @else
                @template.dcis.fragments.homeBriefings(view = view.briefings())
            @endif
        </div>
    </section>
`)
