<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The user profiles of one page as a table or as tiles (ADR-056): part of the list page and the answer to HTMX requests. --%>
@param de.paladinsinn.torg.dcis.web.model.UserProfileListView view

!{var t = view.frame().t();}
<div id="dcis-user-profiles" data-announce="${t.text("userProfiles.list.found", view.total())}">
    @if(view.rows().isEmpty())
        <p class="text-muted">${t.text("userProfiles.list.empty")}</p>
    @elseif(view.tiles())
        <div class="dcis-tile-grid">
            @for(var row : view.rows())
                <article class="card h-100">
                    <div class="card-body">
                        <h2 class="h6 card-title"><a href="${row.url()}">${row.name()}</a></h2>
                        <p class="card-text mb-2">
                            @for(var role : row.roles())
                                <span class="badge text-bg-secondary me-1">${role}</span>
                            @endfor
                        </p>
                        @if(row.deleted())
                            <p class="small text-muted mb-2">${t.text("userProfiles.status.deactivated")}</p>
                        @endif
                        @if(row.canManage())
                            <a class="btn btn-sm btn-outline-primary" href="${row.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("action.edit")}</a>
                        @endif
                    </div>
                </article>
            @endfor
        </div>
    @else
        <div class="table-responsive">
            <table class="table align-middle dcis-stack">
                <thead>
                <tr>
                    <th scope="col">${t.text("userProfiles.name")}</th>
                    <th scope="col">${t.text("userProfiles.roles")}</th>
                    <th scope="col">${t.text("userProfiles.status")}</th>
                    <th scope="col"><span class="visually-hidden">${t.text("userProfiles.actions")}</span></th>
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr>
                        <td data-label="${t.text("userProfiles.name")}"><a href="${row.url()}">${row.name()}</a></td>
                        <td data-label="${t.text("userProfiles.roles")}">
                            @for(var role : row.roles())
                                <span class="badge text-bg-secondary me-1">${role}</span>
                            @endfor
                        </td>
                        <td data-label="${t.text("userProfiles.status")}">${row.deleted() ? t.text("userProfiles.status.deactivated")
                                : (row.publiclyVisible() ? t.text("userProfiles.visibility.public") : t.text("userProfiles.visibility.private"))}</td>
                        <td class="dcis-actions">
                            @if(row.canManage())
                                <a class="btn btn-sm btn-outline-primary" href="${row.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("action.edit")}</a>
                            @endif
                        </td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif
    <nav class="d-flex align-items-center justify-content-center gap-3 mt-4" aria-label="${t.text("list.paging")}">
        @if(view.previousUrl() != null)
            <a class="btn btn-outline-secondary btn-sm" href="${view.previousUrl()}"
               hx-get="${view.previousUrl()}" hx-target="#dcis-user-profiles" hx-swap="outerHTML" hx-push-url="true">
                <i class="bi bi-chevron-left" aria-hidden="true"></i> ${t.text("list.previous")}
            </a>
        @else
            <span class="btn btn-outline-secondary btn-sm disabled" aria-disabled="true"><i class="bi bi-chevron-left" aria-hidden="true"></i> ${t.text("list.previous")}</span>
        @endif
        <span>${t.text("list.page-of", view.page(), view.pages())}</span>
        @if(view.nextUrl() != null)
            <a class="btn btn-outline-secondary btn-sm" href="${view.nextUrl()}"
               hx-get="${view.nextUrl()}" hx-target="#dcis-user-profiles" hx-swap="outerHTML" hx-push-url="true">
                ${t.text("list.next")} <i class="bi bi-chevron-right" aria-hidden="true"></i>
            </a>
        @else
            <span class="btn btn-outline-secondary btn-sm disabled" aria-disabled="true">${t.text("list.next")} <i class="bi bi-chevron-right" aria-hidden="true"></i></span>
        @endif
    </nav>
</div>
