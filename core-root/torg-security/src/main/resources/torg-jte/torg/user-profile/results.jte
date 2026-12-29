<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The user profiles of one page as a table or as tiles (ADR-064): part of the list page and the answer to HTMX
     requests. The list is no live region, so a search does not read the whole list; the application announces the
     short text of data-announce, the number of profiles found, through its own live region (A11Y-20). A profile that the viewer may not open, for example after a search by the id, has no
     link.

     view   the list.
     t      the texts. --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.ListView view
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t

<div id="torg-up-results" data-announce="${t.text("user-profile.list.found", view.paging().total())}">
    @if(view.rows().isEmpty())
        <p class="text-body-secondary">${t.text("user-profile.list.empty")}</p>
    @elseif(view.tiles())
        <ul class="list-unstyled row row-cols-1 row-cols-sm-2 row-cols-xl-3 g-3 torg-up-tiles"
            aria-label="${t.text("user-profile.list.title")}">
            @for(var row : view.rows())
                <li class="col">
                    <div class="card h-100">
                        <div class="card-body">
                            <h2 class="h6 card-title">@if(row.url() != null)<a href="${row.url()}">${row.name()}</a>@else${row.name()}@endif</h2>
                            <p class="card-text mb-2"><code>${row.userName()}</code></p>
                            <p class="card-text mb-0">
                                @for(var role : row.roles())
                                    <span class="badge text-bg-secondary me-1">${role}</span>
                                @endfor
                            </p>
                            @if(view.key() != null && !row.values().isEmpty())
                                <p class="card-text small mt-2 mb-0"><span class="text-body-secondary">${view.key().label()}:</span> ${String.join(", ", row.values())}</p>
                            @endif
                        </div>
                        @if(!view.lean())
                            <div class="card-footer small text-body-secondary">${row.status()}</div>
                        @endif
                    </div>
                </li>
            @endfor
        </ul>
    @else
        <div class="table-responsive">
            <table class="table align-middle">
                <caption class="visually-hidden">${t.text("user-profile.list.title")}</caption>
                <thead>
                <tr>
                    <th scope="col">${t.text("user-profile.field.name")}</th>
                    <th scope="col">${t.text("user-profile.field.userName")}</th>
                    <th scope="col">${t.text("user-profile.field.roles")}</th>
                    @if(view.key() != null)
                        <th scope="col">${view.key().label()}</th>
                    @endif
                    @if(!view.lean())
                        <th scope="col">${t.text("user-profile.field.status")}</th>
                    @endif
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr>
                        <td>@if(row.url() != null)<a href="${row.url()}">${row.name()}</a>@else${row.name()}@endif</td>
                        <td><code>${row.userName()}</code></td>
                        <td>
                            @for(var role : row.roles())
                                <span class="badge text-bg-secondary me-1">${role}</span>
                            @endfor
                        </td>
                        @if(view.key() != null)
                            <td>${String.join(", ", row.values())}</td>
                        @endif
                        @if(!view.lean())
                            <td>${row.status()}</td>
                        @endif
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif
    @if(view.paging().sizes() != null && view.paging().sizes().requested())
        <%-- The filter form stands outside these results; so it keeps the page size of the shown results. --%>
        <input type="hidden" form="torg-up-filter" name="size" value="${view.paging().sizes().size().value()}">
    @endif
    @template.torg.user-profile.pager(paging = view.paging(), hxTarget = "#torg-up-results", t = t)
</div>
