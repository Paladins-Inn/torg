<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.SystemInformationPages.Detail page

@template.admin.layout.page(title = page.chrome().title(), csrf = page.chrome().csrf(), toastRegion = page.chrome().toasts(), editor = page.chrome().editor(), areas = page.chrome().areas(), content = @`
    <h1 class="h3 mb-3"><i class="bi bi-megaphone me-2" aria-hidden="true"></i>${page.text().apply("system-information.title.detail")}</h1>
    @template.torg.system-information.detail(view = page.view(), text = page.text())
`)
