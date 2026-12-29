<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The history of the system information (ADR-059), shared by the Torg Codex and the DCIS: the list of the old
     messages, the most recently archived first, with links to the detail view and to the form, and below it the pager
     of the other lists (torg/paging/pager.jte), which the application renders and passes as content. The pager carries the selector of the page size
     (ADR-054), so this fragment needs no parameter for it.

     rows   the rows, built with SystemInformationViews.row(...); the timestamps are formatted by the application.
     text   the UI texts by key, for example SystemInformationTexts.forLocale(locale).
     pager  the rendered pager; null for none. --%>
@param java.util.List<de.paladinsinn.torg.core.content.systeminformation.web.SystemInformationRow> rows
@param java.util.function.Function<String, String> text
@param gg.jte.Content pager = null

<div class="card border-0 shadow-sm torg-system-information-history">
    @if(rows.isEmpty())
        <div class="card-body">
            <p class="text-body-secondary mb-0">${text.apply("system-information.empty.history")}</p>
        </div>
    @else
        <div class="table-responsive">
            <table class="table table-hover align-middle mb-0">
                <thead>
                <tr>
                    <th scope="col">${text.apply("system-information.column.text")}</th>
                    <th scope="col">${text.apply("system-information.column.start")}</th>
                    <th scope="col">${text.apply("system-information.column.end")}</th>
                    <th scope="col">${text.apply("system-information.column.archived")}</th>
                    <th scope="col">${text.apply("system-information.column.author")}</th>
                    <th scope="col" class="text-end">${text.apply("system-information.column.actions")}</th>
                </tr>
                </thead>
                <tbody>
                @for(var row : rows)
                    <tr>
                        <td><a href="${row.detailUrl()}">${row.excerpt()}</a></td>
                        <td>${row.start() != null ? row.start() : text.apply("system-information.value.no-start")}</td>
                        <td>${row.end() != null ? row.end() : text.apply("system-information.value.no-end")}</td>
                        <td>${row.archived() != null ? row.archived() : text.apply("system-information.status.current")}</td>
                        <td>${row.author() != null ? row.author() : text.apply("system-information.value.no-author")}</td>
                        <td class="text-end text-nowrap">
                            <a class="btn btn-sm btn-outline-secondary" href="${row.detailUrl()}"
                               aria-label="${text.apply("system-information.action.view")}: ${row.excerpt()}">
                                <i class="bi bi-eye" aria-hidden="true"></i>
                            </a>
                            <a class="btn btn-sm btn-outline-primary" href="${row.editUrl()}"
                               aria-label="${text.apply("system-information.action.edit")}: ${row.excerpt()}">
                                <i class="bi bi-pencil" aria-hidden="true"></i>
                            </a>
                        </td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
    @endif
    @if(pager != null)
        ${pager}
    @endif
</div>
