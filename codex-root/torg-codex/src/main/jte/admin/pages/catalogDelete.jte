<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.DeletePage page

@template.admin.layout.page(title = page.chrome().title(), csrf = page.chrome().csrf(), toastRegion = page.chrome().toasts(), editor = page.chrome().editor(), areas = page.chrome().areas(), content = @`
    <nav aria-label="breadcrumb">
        <ol class="breadcrumb">
            <li class="breadcrumb-item"><a href="/admin/catalog/${page.area()}">${page.areaLabel()}</a></li>
            <li class="breadcrumb-item"><a href="${page.recordPath()}">${page.name()}</a></li>
            <li class="breadcrumb-item active" aria-current="page">Delete</li>
        </ol>
    </nav>
    <h1 class="h3 mb-3">Delete ${page.name()}?</h1>
    @if(page.message() != null)
        <div class="alert alert-danger" role="alert" id="editorial-delete-problem">${page.message()}</div>
    @endif
    <p>Readers and editors will no longer find this entry. Its slug stays taken, so a new entry cannot use it. You cannot
        undo the deletion here.</p>
    <form method="post" action="${page.recordPath()}/delete" class="d-flex flex-wrap gap-2">
        @if(page.chrome().csrf() != null)
            <input type="hidden" name="${page.chrome().csrf().parameterName()}" value="${page.chrome().csrf().token()}">
        @endif
        <input type="hidden" name="revision" value="${page.revision()}">
        <button id="editorial-delete-confirm" class="btn btn-danger" type="submit">
            <i class="bi bi-trash me-1" aria-hidden="true"></i>Delete
        </button>
        <a class="btn btn-outline-secondary" href="${page.recordPath()}">Cancel</a>
    </form>
`)
