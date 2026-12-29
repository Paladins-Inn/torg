<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.SystemInformationPages.Overview page

@template.admin.layout.page(title = page.chrome().title(), csrf = page.chrome().csrf(), toastRegion = page.chrome().toasts(), editor = page.chrome().editor(), areas = page.chrome().areas(), content = @`
    <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
        <h1 class="h3 mb-0"><i class="bi bi-megaphone me-2" aria-hidden="true"></i>${page.text().apply("system-information.title.current")}</h1>
        <div class="d-flex gap-2">
            <a class="btn btn-primary" id="system-information-new" href="/admin/system-information/new"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${page.text().apply("system-information.action.new")}</a>
            <a class="btn btn-outline-secondary" id="system-information-history" href="/admin/system-information/history"><i class="bi bi-clock-history me-1" aria-hidden="true"></i>${page.text().apply("system-information.action.history")}</a>
        </div>
    </div>
    @if(page.current() != null)
        @template.torg.system-information.detail(view = page.current(), text = page.text())
    @else
        <p class="text-muted" id="system-information-empty">${page.text().apply("system-information.empty.current")}</p>
    @endif
`)
