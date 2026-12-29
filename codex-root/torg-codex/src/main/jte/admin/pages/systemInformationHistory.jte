<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.SystemInformationPages.History page

@template.admin.layout.page(title = page.chrome().title(), csrf = page.chrome().csrf(), toastRegion = page.chrome().toasts(), editor = page.chrome().editor(), areas = page.chrome().areas(), content = @`
    <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
        <h1 class="h3 mb-0"><i class="bi bi-clock-history me-2" aria-hidden="true"></i>${page.text().apply("system-information.title.history")}</h1>
        <a class="btn btn-outline-secondary" href="/admin/system-information"><i class="bi bi-arrow-left me-1" aria-hidden="true"></i>${page.text().apply("system-information.action.back")}</a>
    </div>
    @template.torg.system-information.history(rows = page.rows(), text = page.text(), pager = @`
        @if(page.pager().selectable())
            @template.torg.paging.pager(page = page.pager().page(), pages = page.pager().pages(), links = page.pager().links(),
                firstUrl = page.pager().firstUrl(), previousUrl = page.pager().previousUrl(), nextUrl = page.pager().nextUrl(),
                lastUrl = page.pager().lastUrl(), summary = @`${page.pager().summary()}`,
                navigation = page.pager().pages() > 1, sizeOptions = page.pager().sizeOptions(),
                selectedSize = page.pager().selectedSize(), sizeAction = "/admin/system-information/history",
                sizeId = "system-information-page-size", sizeLabel = "Entries per page", applyLabel = "Apply",
                sizeNote = page.pager().sizeNote(),
                label = "Pagination", firstLabel = "First page", previousLabel = "Previous page", nextLabel = "Next page",
                lastLabel = "Last page", pageLabel = "Page {0} of {1}", id = "system-information-pagination")
        @endif
    `)
`)
