<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The admin pages of the system information (ADR-059, ADR-065): the sub menu and one of the shared fragments of
     torg-content (detail, form, history). Only the role admin reaches them. The result of an action takes the focus.
     The confirmation dialog of the deletion is the modal of Bootstrap. --%>
@param de.paladinsinn.torg.cen.web.admin.SystemInformationPage page

!{var frame = page.frame();}
!{var t = frame.t();}
!{var text = page.text();}
@template.cen.layout.page(frame = frame, content = @`
    <h1 class="cen-page-title">${frame.title()}</h1>
    @if(page.message() != null)
        <p class="cen-info" id="cen-message" tabindex="-1" autofocus>${page.message()}</p>
    @endif
    <nav aria-label="${frame.title()}">
        <ul class="cen-language-tabs">
            @for(var tab : de.paladinsinn.torg.cen.web.admin.SystemInformationPage.Tab.values())
                <li><a class="cen-language-tab" href="${frame.ctx()}${tab.path()}" aria-current="${tab == page.tab() ? "page" : null}">${text.apply(tab.key())}</a></li>
            @endfor
        </ul>
    </nav>
    <div class="cen-admin">
        @if(page.detail() != null)
            @template.torg.system-information.detail(view = page.detail(), text = text)
        @elseif(page.form() != null)
            @template.torg.system-information.form(form = page.form(), text = text)
        @elseif(page.rows() != null)
            !{var paging = page.paging();}
            @template.torg.system-information.history(rows = page.rows(), text = text, pager = @`
                @template.torg.paging.pager(page = paging.page(), pages = paging.pages(), links = paging.links(),
                    firstUrl = paging.firstUrl(), previousUrl = paging.previousUrl(), nextUrl = paging.nextUrl(),
                    lastUrl = paging.lastUrl(), summary = @`${t.text("list.page-of", paging.page(), paging.pages())}`,
                    navigation = paging.pages() > 1, label = t.text("list.paging"), firstLabel = t.text("list.first"),
                    previousLabel = t.text("list.previous"), nextLabel = t.text("list.next"),
                    lastLabel = t.text("list.last"), pageLabel = t.text("list.page-of", "{0}", "{1}"))
            `)
        @else
            <p>${text.apply("system-information.empty.current")}</p>
        @endif
    </div>
`, scripts = @`<script src="${frame.ctx()}/webjars/bootstrap/dist/js/bootstrap.bundle.min.js" defer></script>`)
