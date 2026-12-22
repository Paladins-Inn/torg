<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The Reports tab of a note to operatives: every report that answers the note, as tiles without image. --%>
@param de.paladinsinn.torg.dcis.web.model.NoteReportsView view

!{var t = view.t();}
<section id="dcis-note-reports" aria-labelledby="dcis-note-reports-heading">
    <h2 class="h5" id="dcis-note-reports-heading"><i class="bi bi-file-earmark-text me-2" aria-hidden="true"></i>${t.text("nto.reports.heading")}</h2>
    @if(view.mayIncludeDeleted())
        <form method="get" action="${view.url()}" class="form-check mb-3"
              hx-get="${view.url()}" hx-target="#dcis-note-reports" hx-swap="outerHTML">
            <input class="form-check-input" id="note-reports-deleted" name="includeDeleted" type="checkbox" value="true" checked="${view.includeDeleted()}">
            <label class="form-check-label" for="note-reports-deleted">${t.text("list.filter.deleted")}</label>
            <button type="submit" class="btn btn-sm btn-outline-secondary ms-2">${t.text("history.filter.apply")}</button>
        </form>
    @endif
    @if(view.tiles().isEmpty())
        <p class="text-muted">${t.text("nto.reports.empty")}</p>
    @else
        <div class="dcis-tile-grid dcis-report-grid">
            @for(var entry : view.tiles())
                <div class="dcis-report-cell">
                    @template.dcis.fragments.activityTile(tile = entry.tile(), t = t)
                    @if(entry.canRestore())
                        <form method="post" action="${entry.tile().url()}/restore" class="mt-1">
                            @if(view.csrf() != null)
                                <input type="hidden" name="${view.csrf().parameterName()}" value="${view.csrf().token()}">
                            @endif
                            <button type="submit" class="btn btn-sm btn-outline-primary"><i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>${t.text("action.restore")}<span class="visually-hidden"> ${entry.tile().name()}</span></button>
                        </form>
                    @endif
                </div>
            @endfor
        </div>
    @endif
    <nav class="d-flex align-items-center gap-2 mt-3" aria-label="${t.text("nto.reports.heading")}">
        @if(view.previousUrl() != null)
            <button type="button" class="btn btn-sm btn-outline-secondary" hx-get="${view.previousUrl()}"
                    hx-target="#dcis-note-reports" hx-swap="outerHTML"><i class="bi bi-chevron-left me-1" aria-hidden="true"></i>${t.text("list.previous")}</button>
        @endif
        <span class="small">${t.text("list.page-of", view.page(), view.pages())}</span>
        @if(view.nextUrl() != null)
            <button type="button" class="btn btn-sm btn-outline-secondary" hx-get="${view.nextUrl()}"
                    hx-target="#dcis-note-reports" hx-swap="outerHTML">${t.text("list.next")}<i class="bi bi-chevron-right ms-1" aria-hidden="true"></i></button>
        @endif
    </nav>
</section>
