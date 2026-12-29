<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.TeaserViewModel model

@template.codex.layout.page(title = model.entryName() + " (Locked)", nav = model.nav(), content = @`
    <nav aria-label="breadcrumb" class="mb-3">
        <ol class="breadcrumb small mb-0">
            <li class="breadcrumb-item"><a href="/">Home</a></li>
            <li class="breadcrumb-item"><a href="${model.area().canonicalPath()}">${model.area().displayName()}</a></li>
            <li class="breadcrumb-item active" aria-current="page">${model.entryName()}</li>
        </ol>
    </nav>

    <section class="card border-warning shadow-sm my-4">
        <div class="card-header bg-warning-subtle d-flex justify-content-between align-items-center">
            <span class="fw-semibold">
                <i class="bi bi-lock-fill me-2" aria-hidden="true"></i>Purchase Required
            </span>
            <span class="d-flex flex-wrap align-items-center gap-2">
                @if(model.editUrl() != null)
                    <a class="btn btn-sm btn-outline-secondary" href="${model.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>Edit</a>
                @endif
                <span class="badge text-bg-secondary">${model.area().singularName()}</span>
            </span>
        </div>
        <div class="card-body p-4">
            <h1 class="h3 mb-2">${model.entryName()}</h1>
            <p class="text-muted mb-4">
                Full rules and statistics for this ${model.area().singularName().toLowerCase()} are available when you own at least one of the following Torg: Eternity publication(s):
            </p>

            <div class="row row-cols-1 row-cols-sm-2 row-cols-md-3 row-cols-xl-4 g-3 mb-4">
                @for(var pub : model.requiredProducts())
                    @template.codex.fragments.publicationTile(pub = pub)
                @endfor
            </div>

            @if(!model.nav().signedIn())
                <div class="alert alert-light border d-flex flex-wrap justify-content-between align-items-center gap-2 mb-0">
                    <span>Already own one of these publications on DriveThruRPG?</span>
                    <a href="/login" class="btn btn-sm btn-warning">
                        <i class="bi bi-key-fill me-1" aria-hidden="true"></i>Sign In to Unlock
                    </a>
                </div>
            @endif
        </div>
    </section>
    <script src="/js/publication-thumbnails.js" defer></script>
`)
