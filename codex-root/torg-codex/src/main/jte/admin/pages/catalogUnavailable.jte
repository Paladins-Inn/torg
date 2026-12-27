<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Chrome page

@template.admin.layout.page(title = page.title(), csrf = page.csrf(), toastRegion = page.toasts(), editor = page.editor(), areas = page.areas(), content = @`
    <%-- The message is a toast too (messages.js, ADR-024); it stays in the page, which has no other content. --%>
    <div hidden data-torg-message="error" data-torg-message-title="Permissions not checked">Editorial permissions cannot be checked right now, so nothing was shown or saved. Please try again later.</div>
    <div class="alert alert-danger">
        Editorial permissions cannot be checked right now, so nothing was shown or saved. Please try again later.
        <a class="alert-link" href="/admin">Back to the catalog</a>
    </div>
`)
