<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A paged list of a tab of a decision point (ADR-062): the missions, the reports, or the notes to operatives. Part of
     the detail page and the answer to the HTMX paging requests, which swap the list in place. --%>
@param de.paladinsinn.torg.dcis.web.model.LinkListView view

!{var t = view.t();}
<div id="${view.id()}" data-announce="${t.text("decision-point.entries.found", view.paging().total())}">
    @if(view.rows().isEmpty())
        <p class="text-muted">${view.empty()}</p>
    @else
        <ul class="list-group mb-2">
            @for(var row : view.rows())
                <li class="list-group-item d-flex flex-wrap justify-content-between align-items-center gap-2">
                    <a href="${row.url()}">${row.name()}</a>
                    <div class="d-flex gap-2 align-items-center">
                        @if(row.badge() != null)<span class="badge text-bg-secondary">${row.badge()}</span>@endif
                        <div class="text-end">@template.dcis.fragments.ced(t = t, ced = row.ced(), label = t.text("ced.real-date"), date = row.date())</div>
                    </div>
                </li>
            @endfor
        </ul>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t, hxTarget = "#" + view.id())
</div>
