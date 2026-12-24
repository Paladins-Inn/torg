<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The arbitrations of one page as a table or as tiles (ADR-060): part of the list page and the answer to HTMX
     requests. After a swap, data-announce puts the number of found arbitrations into the live region. --%>
@param de.paladinsinn.torg.dcis.web.model.ArbitrationListView view

!{var t = view.frame().t();}
<div id="dcis-arbitrations" data-announce="${t.text("arbitration.list.found", view.paging().total())}">
    @if(view.rows().isEmpty())
        <p class="text-muted">${t.text("arbitration.list.empty")}</p>
    @elseif(view.tiles())
        <div class="dcis-tile-grid dcis-tile-grid-wide">
            @for(var row : view.rows())
                @template.dcis.fragments.arbitrationTile(tile = row, t = t)
            @endfor
        </div>
    @else
        <div class="table-responsive">
            <table class="table align-middle dcis-stack">
                <caption class="visually-hidden">${t.text("arbitration.list.heading")}</caption>
                <thead>
                <tr>
                    <th scope="col">${t.text("arbitration.name")}</th>
                    <th scope="col">${t.text("arbitration.subject")}</th>
                    <th scope="col">${t.text("arbitration.status")}</th>
                    <th scope="col">${t.text("arbitration.judge")}</th>
                    <th scope="col">${t.text("arbitration.created")}</th>
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr class="${row.deleted() ? "text-muted" : ""}">
                        <td data-label="${t.text("arbitration.name")}"><a href="${row.url()}">${row.name()}</a></td>
                        <td data-label="${t.text("arbitration.subject")}">${row.subject()}</td>
                        <td data-label="${t.text("arbitration.status")}"><span class="badge ${row.statusCss()}">${row.status()}</span></td>
                        <td data-label="${t.text("arbitration.judge")}">${row.judge()}</td>
                        <td data-label="${t.text("arbitration.created")}">${row.created()}</td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t, hxTarget = "#dcis-arbitrations", hxPushUrl = true)
</div>
