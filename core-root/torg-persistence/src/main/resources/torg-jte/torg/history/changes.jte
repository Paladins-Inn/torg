<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The values before and after the change of a history entry (ADR-066): a fragment that torg/history/history.jte loads when
     the reader opens an entry. The application removed every field that the reader may not see. --%>
@param de.paladinsinn.torg.core.persistence.history.web.ChangesView view

!{var t = view.t();}
@if(!view.previousKnown())
    <p class="small text-body-secondary mb-1">${t.text("history.changes.previous-unknown")}</p>
@endif
@if(view.rows().isEmpty())
    <p class="small text-body-secondary mb-0">${t.text("history.changes.empty")}</p>
@else
    <table class="table table-sm torg-history-values mb-0">
        <caption class="visually-hidden">${t.text("history.changes")}</caption>
        <thead>
        <tr>
            <th scope="col">${t.text("history.changes.field")}</th>
            <th scope="col">${t.text("history.changes.before")}</th>
            <th scope="col">${t.text("history.changes.after")}</th>
        </tr>
        </thead>
        <tbody>
        @for(var row : view.rows())
            <tr>
                <th scope="row">${row.field()}</th>
                <td data-label="${t.text("history.changes.before")}">@template.torg.history.values(values = row.before(), empty = t.text(view.previousKnown() ? "history.value.empty" : "history.changes.unknown"))</td>
                <td data-label="${t.text("history.changes.after")}">@template.torg.history.values(values = row.after(), empty = t.text("history.value.empty"))</td>
            </tr>
        @endfor
        </tbody>
    </table>
@endif
