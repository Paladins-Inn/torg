<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The user profiles of one page (ADR-064): part of the list page and the answer to HTMX requests.

     view   the list.
     t      the texts. --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.ListView view
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t

<div id="torg-up-results" aria-live="polite">
    @if(view.rows().isEmpty())
        <p class="text-body-secondary">${t.text("user-profile.list.empty")}</p>
    @else
        <div class="table-responsive">
            <table class="table align-middle">
                <caption class="visually-hidden">${t.text("user-profile.list.title")}</caption>
                <thead>
                <tr>
                    <th scope="col">${t.text("user-profile.field.name")}</th>
                    <th scope="col">${t.text("user-profile.field.userName")}</th>
                    <th scope="col">${t.text("user-profile.field.roles")}</th>
                    @if(!view.lean())
                        <th scope="col">${t.text("user-profile.field.status")}</th>
                    @endif
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr>
                        <td><a href="${row.url()}">${row.name()}</a></td>
                        <td><code>${row.userName()}</code></td>
                        <td>
                            @for(var role : row.roles())
                                <span class="badge text-bg-secondary me-1">${role}</span>
                            @endfor
                        </td>
                        @if(!view.lean())
                            <td>${row.status()}</td>
                        @endif
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif
    @template.torg.user-profile.pager(paging = view.paging(), hxTarget = "#torg-up-results", t = t)
</div>
