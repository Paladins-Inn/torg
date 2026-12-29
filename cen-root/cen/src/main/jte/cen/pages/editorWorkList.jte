<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The work list of the editors (ADR-065): the articles of the faction in a table, in one tab for the unpublished and one
     for the published articles, in pages. The tabs and the filters have an address each, so they work without JavaScript. The
     table scrolls sideways on a narrow screen; its last column with the actions stays visible. A row is edited or deleted with
     its links, and the check boxes select rows for the common deletion, which asks on a page of its own (editorDelete.jte). The
     script cen-work-list.js adds the check box in the header that selects every row. --%>
@param de.paladinsinn.torg.cen.web.editor.WorkListPage page

!{var frame = page.frame();}
!{var t = frame.page().t();}
@template.cen.layout.page(frame = frame.page(), content = @`
    <h1 class="cen-page-title">${frame.page().title()}</h1>
    <nav aria-label="${t.text("editor.tabs")}">
        <ul class="nav nav-tabs cen-tabs">
            @for(var tab : page.tabs())
                <li class="nav-item"><a class="nav-link${tab.current() ? " active" : ""}" href="${tab.href()}" aria-current="${tab.current() ? "page" : null}">${tab.label()}</a></li>
            @endfor
        </ul>
    </nav>
    <form method="get" class="cen-filter" aria-label="${t.text("editor.filter")}">
        @for(var parameter : page.kept().entrySet())
            <input type="hidden" name="${parameter.getKey()}" value="${parameter.getValue()}">
        @endfor
        <div>
            <label class="form-label" for="cen-filter-faction">${t.text("editor.filter.faction")}</label>
            <select class="form-select" id="cen-filter-faction" name="faction">
                @for(var choice : page.factions())
                    <option value="${choice.value()}" selected="${choice.selected()}">${choice.label()}</option>
                @endfor
            </select>
        </div>
        @if(!page.published())
            <div>
                <label class="form-label" for="cen-filter-state">${t.text("editor.filter.state")}</label>
                <select class="form-select" id="cen-filter-state" name="state">
                    @for(var choice : page.states())
                        <option value="${choice.value()}" selected="${choice.selected()}">${choice.label()}</option>
                    @endfor
                </select>
            </div>
        @endif
        <div>
            <label class="form-label" for="cen-filter-kind">${t.text("editor.filter.kind")}</label>
            <select class="form-select" id="cen-filter-kind" name="kind">
                @for(var choice : page.kinds())
                    <option value="${choice.value()}" selected="${choice.selected()}">${choice.label()}</option>
                @endfor
            </select>
        </div>
        <div class="form-check">
            <input class="form-check-input" type="checkbox" id="cen-filter-notice" name="notice" value="true" checked="${page.notice()}">
            <label class="form-check-label" for="cen-filter-notice">${t.text("editor.filter.notice")}</label>
        </div>
        <button type="submit" class="btn cen-button-primary"><i class="bi bi-funnel me-1" aria-hidden="true"></i>${t.text("editor.filter.apply")}</button>
    </form>
    <p class="cen-work-count">${page.count()}</p>
    @if(page.entries().isEmpty())
        <p class="cen-empty">${t.text("editor.work-list.empty")}</p>
    @else
        <form method="post" action="${page.deleteUrl()}" data-cen-work-list>
            <input type="hidden" name="${frame.csrfName()}" value="${frame.csrfToken()}">
            @for(var parameter : page.all().entrySet())
                <input type="hidden" name="${parameter.getKey()}" value="${parameter.getValue()}">
            @endfor
            <p class="cen-work-bar"><button type="submit" class="btn btn-sm cen-button-danger"><i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("editor.work-list.delete-selected")}</button></p>
            <div class="table-responsive cen-work-table" role="region" aria-labelledby="cen-work-caption" tabindex="0">
                <table class="table align-middle">
                    <caption class="visually-hidden" id="cen-work-caption">${page.tabs().stream().filter(tab -> tab.current()).findFirst().orElseThrow().label()}</caption>
                    <thead>
                    <tr>
                        <th scope="col" class="cen-work-select"><input class="form-check-input" type="checkbox" id="cen-select-all" aria-label="${t.text("editor.work-list.select-all")}" hidden></th>
                        <th scope="col">${t.text("editor.field.title")}</th>
                        @if(!page.published())
                            <th scope="col">${t.text("editor.filter.state")}</th>
                        @endif
                        <th scope="col">${t.text("editor.source.kind")}</th>
                        <th scope="col"><abbr title="${t.text("ced.name")}">${t.text("ced.short")}</abbr></th>
                        <th scope="col">${t.text("editor.source.happened")}</th>
                        <th scope="col">${t.text("editor.modified")}</th>
                        <th scope="col">${t.text("editor.languages")}</th>
                        @if(!page.published())
                            <th scope="col">${t.text("editor.expiry")}</th>
                        @endif
                        <th scope="col" class="cen-work-actions">${t.text("editor.actions")}</th>
                    </tr>
                    </thead>
                    <tbody>
                    @for(var entry : page.entries())
                        <tr class="cen-work-entry">
                            <td class="cen-work-select"><input class="form-check-input" type="checkbox" name="article" value="${entry.id()}" aria-label="${t.text("editor.work-list.select", entry.title())}"></td>
                            <th scope="row" class="cen-work-title"><span lang="en">${entry.title()}</span>
                                @if(entry.notice() != null)
                                    <p class="cen-notice"><i class="bi bi-exclamation-triangle-fill" aria-hidden="true"></i> ${entry.notice()}</p>
                                @endif
                            </th>
                            @if(!page.published())
                                <td>${entry.state()}</td>
                            @endif
                            <td>${entry.kind()}</td>
                            <td class="cen-work-date cen-work-ced">${entry.ced()}</td>
                            <td class="cen-work-date">${entry.happened()}</td>
                            <td class="cen-work-date">${entry.modified()}</td>
                            <td>${entry.languages()}</td>
                            @if(!page.published())
                                <td class="cen-work-expiry">${entry.expiry()}</td>
                            @endif
                            <td class="cen-work-actions">
                                <a class="btn btn-sm cen-button" href="${entry.href()}"><i class="bi bi-pencil" aria-hidden="true"></i><span class="visually-hidden">${t.text("editor.work-list.edit", entry.title())}</span></a>
                                <a class="btn btn-sm cen-button-danger" href="${entry.deleteHref()}"><i class="bi bi-trash" aria-hidden="true"></i><span class="visually-hidden">${t.text("editor.work-list.delete", entry.title())}</span></a>
                            </td>
                        </tr>
                    @endfor
                    </tbody>
                </table>
            </div>
            <p class="cen-work-bar"><button type="submit" class="btn btn-sm cen-button-danger"><i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("editor.work-list.delete-selected")}</button></p>
        </form>
        @template.cen.fragments.pager(t = t, pager = page.pager())
    @endif
`, scripts = @`<script src="${frame.page().ctx()}/js/cen-work-list.js" defer></script>`)
