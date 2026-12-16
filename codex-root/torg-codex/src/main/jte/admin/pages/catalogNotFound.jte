<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Chrome page

@template.admin.layout.page(title = page.title(), csrf = page.csrf(), toastRegion = page.toasts(), editor = page.editor(), areas = page.areas(), content = @`
    <div class="alert alert-secondary" role="alert">
        The entry does not exist or is not editable with your editorial permissions.
        <a class="alert-link" href="/admin">Back to the catalog</a>
    </div>
`)
