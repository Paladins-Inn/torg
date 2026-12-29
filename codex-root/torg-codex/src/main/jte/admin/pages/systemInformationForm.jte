<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.SystemInformationPages.Form page

@template.admin.layout.page(title = page.chrome().title(), csrf = page.chrome().csrf(), toastRegion = page.chrome().toasts(), editor = page.chrome().editor(), areas = page.chrome().areas(), content = @`
    <h1 class="h3 mb-3"><i class="bi bi-megaphone me-2" aria-hidden="true"></i>${page.heading()}</h1>
    @template.torg.system-information.form(form = page.form(), text = page.text())
`)
