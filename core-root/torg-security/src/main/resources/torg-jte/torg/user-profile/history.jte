<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The history tab of a user profile (ADR-064), loaded by HTMX: the events, the newest first, without secrets.

     view   the history.
     t      the texts. --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.HistoryView view
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t

<div id="torg-up-history">
    @if(view.rows().isEmpty())
        <p class="text-body-secondary">${t.text("user-profile.history.empty")}</p>
    @else
        <div class="table-responsive">
            <table class="table table-sm align-middle">
                <caption class="visually-hidden">${t.text("user-profile.tab.history")}</caption>
                <thead>
                <tr>
                    <th scope="col">${t.text("user-profile.history.created")}</th>
                    <th scope="col">${t.text("user-profile.history.type")}</th>
                    <th scope="col">${t.text("user-profile.history.data")}</th>
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr>
                        <td class="text-nowrap">${row.created()}</td>
                        <td>${row.type()}
                            @if(row.byOther())
                                <span class="badge text-bg-light border ms-1">${t.text("user-profile.history.by-other")}</span>
                            @endif
                        </td>
                        <td>${row.data()}</td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif
    @template.torg.user-profile.pager(paging = view.paging(), hxTarget = "#torg-up-history", t = t)
</div>
