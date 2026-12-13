@param de.paladinsinn.torg.codex.web.admin.EditorialViews.ListPage page

@template.admin.layout.page(title = page.chrome().title(), csrf = page.chrome().csrf(), toastRegion = page.chrome().toasts(), editor = page.chrome().editor(), content = @`
    <nav class="mb-3" aria-label="Catalog categories">
        <ul class="nav nav-pills flex-wrap gap-1" id="editorial-areas">
            @for(var area : page.areas())
                <li class="nav-item">
                    <a class="nav-link py-1 px-2 ${area.checked() ? "active" : ""}" href="${area.value()}"
                       aria-current="${area.checked() ? "page" : null}">${area.label()}</a>
                </li>
            @endfor
        </ul>
    </nav>
    <div class="d-flex align-items-center justify-content-between mb-3">
        <h1 class="h3 mb-0"><i class="bi bi-pencil-square me-2"></i>${page.areaLabel()}</h1>
        <a class="btn btn-outline-primary" id="editorial-create" href="${page.createPath()}">
            <i class="bi bi-plus-lg me-1"></i>New entry
        </a>
    </div>
    <form class="row g-2 mb-3" method="get" action="/admin/catalog/${page.area()}" role="search">
        <div class="col-auto flex-grow-1">
            <label class="visually-hidden" for="editorial-search">Search by name</label>
            <input class="form-control" id="editorial-search" type="search" name="q" value="${page.query()}"
                   placeholder="Search by name">
        </div>
        <div class="col-auto">
            <button class="btn btn-primary" type="submit"><i class="bi bi-search me-1"></i>Search</button>
        </div>
    </form>
    <div id="editorial-results">
        @if(page.hits().isEmpty())
            <p class="text-muted">No editable entries found.</p>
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
            <a class="btn btn-outline-secondary mt-3" href="${page.nextPath()}">More results</a>
        @endif
    </div>
`)
