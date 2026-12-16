<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Chrome page

@template.admin.layout.page(title = page.title(), csrf = page.csrf(), toastRegion = page.toasts(), editor = page.editor(), areas = page.areas(), content = @`
    <div class="alert alert-danger" role="alert">
        Editorial permissions cannot be checked right now, so nothing was shown or saved. Please try again later.
        <a class="alert-link" href="/admin">Back to the catalog</a>
    </div>
`)
