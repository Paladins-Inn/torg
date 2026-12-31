<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.Chrome page

@template.admin.layout.page(title = page.title(), csrf = page.csrf(), toastRegion = page.toasts(), editor = page.editor(), areas = page.areas(), content = @`
    <h1 class="h3 mb-3"><i class="bi bi-broadcast me-2" aria-hidden="true"></i>Catalog entries for other systems</h1>
    <p>Other systems, such as the DCIS, take the catalog entries over from the Torg Codex: what an anonymous reader sees
        of them. Each change reaches them on its own.</p>
    <p>Send all of them again after a data load, after a fault of the message broker, or for a new system. The entries
        themselves do not change.</p>
    <form method="post" action="/admin/catalog-events">
        @if(page.csrf() != null)
            <input type="hidden" name="${page.csrf().parameterName()}" value="${page.csrf().token()}">
        @endif
        <button id="catalog-events-send" class="btn btn-primary" type="submit">
            <i class="bi bi-send me-1" aria-hidden="true"></i>Send all catalog entries again
        </button>
    </form>
`)
