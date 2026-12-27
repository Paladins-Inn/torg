<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The work list of the editors (ADR-065): the filters as a GET form, so every view has an address, and the articles of
     the faction by state, the latest change first, in pages. A state that began on an earlier page says so in its
     heading; the numbers count all pages. --%>
@param de.paladinsinn.torg.cen.web.editor.WorkListPage page

!{var frame = page.frame();}
!{var t = frame.page().t();}
@template.cen.layout.page(frame = frame.page(), content = @`
    <h1 class="cen-page-title">${frame.page().title()}</h1>
    <form method="get" class="cen-filter" aria-label="${t.text("editor.filter")}">
        <div>
            <label class="form-label" for="cen-filter-faction">${t.text("editor.filter.faction")}</label>
            <select class="form-select" id="cen-filter-faction" name="faction">
                @for(var choice : page.factions())
                    <option value="${choice.value()}" selected="${choice.selected()}">${choice.label()}</option>
                @endfor
            </select>
        </div>
        <div>
            <label class="form-label" for="cen-filter-state">${t.text("editor.filter.state")}</label>
            <select class="form-select" id="cen-filter-state" name="state">
                @for(var choice : page.states())
                    <option value="${choice.value()}" selected="${choice.selected()}">${choice.label()}</option>
                @endfor
            </select>
        </div>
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
        <button type="submit" class="btn cen-button-primary">${t.text("editor.filter.apply")}</button>
    </form>
    <p class="cen-work-count">${page.count()}</p>
    @if(!page.jumps().isEmpty())
        <nav aria-label="${t.text("editor.work-list.groups")}">
            <ul class="cen-work-jumps">
                @for(var jump : page.jumps())
                    <li><a href="${jump.href()}">${jump.label()}</a></li>
                @endfor
            </ul>
        </nav>
    @endif
    @for(var group : page.groups())
        <section class="cen-work-group" aria-labelledby="${group.id()}">
            <h2 id="${group.id()}" class="cen-section-title">${group.title()}</h2>
            <ul class="cen-work-list">
                @for(var entry : group.entries())
                    <li class="cen-work-entry">
                        <h3 class="cen-teaser-title" lang="en"><a href="${entry.href()}">${entry.title()}</a></h3>
                        @if(entry.notice() != null)
                            <p class="cen-notice"><i class="bi bi-exclamation-triangle-fill" aria-hidden="true"></i> ${entry.notice()}</p>
                        @endif
                        <dl class="cen-facts">
                            <div><dt>${t.text("editor.source.kind")}</dt><dd>${entry.kind()}</dd></div>
                            @if(entry.happened() != null)
                                <div><dt>${t.text("editor.source.happened")}</dt><dd>${entry.happened()}</dd></div>
                            @endif
                            <div><dt>${t.text("editor.modified")}</dt><dd>${entry.modified()}</dd></div>
                            <div><dt>${t.text("editor.languages")}</dt><dd>${entry.languages()}</dd></div>
                            @if(entry.expiry() != null)
                                <div><dt>${t.text("editor.expiry")}</dt><dd>${entry.expiry()}</dd></div>
                            @endif
                        </dl>
                    </li>
                @endfor
            </ul>
        </section>
    @endfor
    !{var paging = page.paging();}
    @if(paging.pages() > 1)
        @template.torg.paging.pager(page = paging.page(), pages = paging.pages(), links = paging.links(),
            firstUrl = paging.firstUrl(), previousUrl = paging.previousUrl(), nextUrl = paging.nextUrl(),
            lastUrl = paging.lastUrl(), summary = @`${t.text("list.page-of", paging.page(), paging.pages())}`,
            label = t.text("list.paging"), firstLabel = t.text("list.first"), previousLabel = t.text("list.previous"),
            nextLabel = t.text("list.next"), lastLabel = t.text("list.last"),
            pageLabel = t.text("list.page-of", "{0}", "{1}"),
            cssClass = "cen-pager d-flex flex-wrap justify-content-between align-items-center gap-2")
    @endif
`)
