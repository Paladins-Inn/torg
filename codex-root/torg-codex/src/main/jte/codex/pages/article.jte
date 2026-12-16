<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.ArticleViewModel model

@template.codex.layout.page(title = model.title(), nav = model.nav(), content = @`
    <nav aria-label="breadcrumb" class="mb-3">
        <ol class="breadcrumb small mb-0">
            <li class="breadcrumb-item"><a href="/">Home</a></li>
            <li class="breadcrumb-item active" aria-current="page">${model.title()}</li>
        </ol>
    </nav>

    <article class="codex-article card border-0 shadow-sm mb-4">
        <div class="card-body p-4">
            <header class="pb-3 mb-4 border-bottom">
                <h1 class="h2 mb-0">${model.title()}</h1>
            </header>
            @template.codex.fragments.richText(content = model.content())
        </div>
    </article>
`)
