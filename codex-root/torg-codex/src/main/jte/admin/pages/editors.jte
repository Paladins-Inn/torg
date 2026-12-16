<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.EditorsPage page

@template.admin.layout.page(title = page.chrome().title(), csrf = page.chrome().csrf(), toastRegion = page.chrome().toasts(), editor = page.chrome().editor(), areas = page.chrome().areas(), content = @`
    <div class="d-flex align-items-center justify-content-between mb-3">
        <h1 class="h3 mb-0"><i class="bi bi-person-badge me-2"></i>Display names</h1>
        <a class="btn btn-outline-secondary" href="/admin">Back to the catalog</a>
    </div>
    <p class="text-muted">Your display name is shown wherever the administration names an editor. It must be unique
        and grants no permissions.</p>
    @if(page.message() != null)
        <div class="alert alert-${page.message().level()}" id="editor-message"
             role="${"danger".equals(page.message().level()) ? "alert" : "status"}">${page.message().text()}</div>
    @endif
    <section class="mb-4" aria-labelledby="editor-self-heading">
        <h2 class="h5" id="editor-self-heading">Your display name</h2>
        @template.admin.fragments.editorName(row = page.self(), csrf = page.chrome().csrf())
    </section>
    @if(!page.others().isEmpty())
        <section aria-labelledby="editor-others-heading">
            <h2 class="h5" id="editor-others-heading">Other editors</h2>
            <p class="text-muted">As editor-in-chief you may correct any editor's display name.</p>
            @for(var row : page.others())
                @template.admin.fragments.editorName(row = row, csrf = page.chrome().csrf())
            @endfor
        </section>
    @endif
`)
