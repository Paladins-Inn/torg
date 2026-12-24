<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.ReportListView view

!{var t = view.frame().t();}
<div id="dcis-results" data-announce="${t.text("reports.list.found", view.paging().total())}">
    <h2 class="h5 mb-3"><i class="bi bi-file-earmark-text me-2" aria-hidden="true"></i>${t.text("reports.list.heading")}</h2>
    @if(view.tiles().isEmpty())
        <p class="text-muted">${t.text("reports.list.empty")}</p>
    @else
        <div class="dcis-tile-grid dcis-report-grid">
            @for(var entry : view.tiles())
                <div class="dcis-report-cell">
                    @template.dcis.fragments.activityTile(tile = entry.tile(), t = t, locked = entry.tile().deleted() && !view.frame().manager())
                    @if(entry.canRestore())
                        <form method="post" action="${entry.tile().url()}/restore" class="mt-1">
                            @if(view.frame().csrf() != null)
                                <input type="hidden" name="${view.frame().csrf().parameterName()}" value="${view.frame().csrf().token()}">
                            @endif
                            <button type="submit" class="btn btn-sm btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}<span class="visually-hidden"> ${entry.tile().name()}</span></button>
                        </form>
                    @endif
                </div>
            @endfor
        </div>
    @endif
    @template.dcis.fragments.paging(paging = view.paging(), t = t, hxTarget = "#dcis-results", hxPushUrl = true)
</div>
