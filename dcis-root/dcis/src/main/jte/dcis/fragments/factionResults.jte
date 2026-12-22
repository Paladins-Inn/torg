<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The factions of one page (ADR-043): part of the list page and the answer to the HTMX paging requests. --%>
@param de.paladinsinn.torg.dcis.web.model.FactionListView view

!{var t = view.frame().t();}
<div id="dcis-factions" data-announce="${t.text("factions.list.found", view.total())}">
    @if(view.rows().isEmpty())
        <p class="text-muted">${t.text("factions.list.empty")}</p>
    @else
        <div class="table-responsive">
            <table class="table align-middle">
                <thead>
                <tr>
                    <th scope="col">${t.text("factions.name")}</th>
                    <th scope="col">${t.text("factions.cosm")}</th>
                    <th scope="col">${t.text("factions.slug")}</th>
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr>
                        <td><a href="${row.url()}">${row.name()}</a></td>
                        <td>@template.dcis.fragments.cosmBadge(cosm = row.cosm())</td>
                        <td><code>${row.slug()}</code></td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif
    <nav class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="${t.text("list.paging")}">
        @if(view.previousUrl() != null)
            <a class="btn btn-outline-secondary btn-sm" href="${view.previousUrl()}"
               hx-get="${view.previousUrl()}" hx-target="#dcis-factions" hx-swap="outerHTML" hx-push-url="true">
                <i class="bi bi-chevron-left" aria-hidden="true"></i> ${t.text("list.previous")}
            </a>
        @else
            <span class="btn btn-outline-secondary btn-sm disabled" aria-disabled="true"><i class="bi bi-chevron-left" aria-hidden="true"></i> ${t.text("list.previous")}</span>
        @endif
        <span>${t.text("list.page-of", view.page(), view.pages())}</span>
        @if(view.nextUrl() != null)
            <a class="btn btn-outline-secondary btn-sm" href="${view.nextUrl()}"
               hx-get="${view.nextUrl()}" hx-target="#dcis-factions" hx-swap="outerHTML" hx-push-url="true">
                ${t.text("list.next")} <i class="bi bi-chevron-right" aria-hidden="true"></i>
            </a>
        @else
            <span class="btn btn-outline-secondary btn-sm disabled" aria-disabled="true">${t.text("list.next")} <i class="bi bi-chevron-right" aria-hidden="true"></i></span>
        @endif
    </nav>
</div>
