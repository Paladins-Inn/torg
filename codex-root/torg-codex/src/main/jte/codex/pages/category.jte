<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.TableViewModel model

@template.codex.layout.page(title = model.area().displayName(), nav = model.nav(), content = @`
    @if(model.filterPanel().publicationParam() != null)
        <div hx-history="false">
    @endif
    <header class="mb-4">
        <h1 class="h3 mb-1">
            <i class="bi ${model.area().icon()} me-2 text-primary" aria-hidden="true"></i>${model.area().displayName()}
        </h1>
        <p class="text-muted mb-0">${model.area().description()}</p>
    </header>

    @template.codex.fragments.filterPanel(filter = model.filterPanel())

    <div id="catalog-status" class="visually-hidden" role="status" aria-live="polite" aria-atomic="true"></div>

    <%-- The status region above announces the results and reports their failed requests, so notifications.js neither
         announces them nor shows a toast (A11Y-19, A11Y-20). --%>
    <div id="catalog-results" data-reports-failures data-announces-itself>
        @template.codex.fragments.categoryResults(model = model)
    </div>
    @if(model.filterPanel().publicationParam() != null)
        </div>
    @endif
    @if(model.area() == de.paladinsinn.torg.codex.domain.catalog.CatalogArea.PUBLICATION)
        <script src="/js/publication-thumbnails.js" defer></script>
    @endif
`)
