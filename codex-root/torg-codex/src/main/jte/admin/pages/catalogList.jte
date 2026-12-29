<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.admin.EditorialViews.ListPage page

@template.admin.layout.page(title = page.chrome().title(), csrf = page.chrome().csrf(), toastRegion = page.chrome().toasts(), editor = page.chrome().editor(), areas = page.chrome().areas(), content = @`
    <div class="d-flex align-items-center justify-content-between mb-3">
        <h1 class="h3 mb-0"><i class="bi bi-pencil-square me-2" aria-hidden="true"></i>${page.areaLabel()}</h1>
        <a class="btn btn-outline-primary" id="editorial-create" href="${page.createPath()}">
            <i class="bi bi-plus-lg me-1" aria-hidden="true"></i>New entry
        </a>
    </div>
    <form class="row g-2 mb-3" method="get" action="/admin/catalog/${page.area()}" role="search">
        <div class="col-auto flex-grow-1">
            <label class="visually-hidden" for="editorial-search">Search by name</label>
            <input class="form-control" id="editorial-search" type="search" name="q" value="${page.query()}"
                   placeholder="Search by name">
        </div>
        <div class="col-auto">
            <button class="btn btn-primary" type="submit"><i class="bi bi-search me-1" aria-hidden="true"></i>Search</button>
        </div>
    </form>
    <div id="editorial-results">
        @if(page.hits().isEmpty())
            <p class="text-muted">No entries found within your editorial scope.</p>
        @else
            <ul class="list-group">
                @for(var hit : page.hits())
                    <li class="list-group-item list-group-item-action">
                        <a class="stretched-link text-decoration-none" href="${hit.path()}" data-record="${hit.id().toString()}">${hit.name()}</a>
                    </li>
                @endfor
            </ul>
        @endif
        @if(page.nextPath() != null)
            <a class="btn btn-outline-secondary mt-3" href="${page.nextPath()}"><i class="bi bi-arrow-down-circle me-1" aria-hidden="true"></i>More results</a>
        @endif
    </div>
`)
