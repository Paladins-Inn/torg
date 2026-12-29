<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.HomeViewModel model

@template.codex.layout.page(title = "Home", nav = model.nav(), content = @`

    <section class="mb-5" aria-labelledby="categories-heading">
        <h2 id="categories-heading" class="h4 mb-3">
            <i class="bi bi-grid-3x3-gap me-2" aria-hidden="true"></i>Codex Categories
        </h2>
        <div class="row row-cols-1 row-cols-sm-2 row-cols-md-3 row-cols-xl-4 g-3">
            @for(var card : model.categories())
                @template.codex.fragments.categoryTile(
                    area = card.area(),
                    count = card.accessibleCount(),
                    href = card.area().canonicalPath(),
                    ariaLabel = "Browse " + card.area().displayName()
                )
            @endfor
        </div>
    </section>

    <section class="card border-0 shadow-sm mb-4">
        <div class="card-body p-4">
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-3">
                <div>
                    <h1 class="h3 mb-1">Torg: Eternity Reference Codex</h1>
                    @if(model.nav().signedIn())
                        <p class="text-muted mb-0">
                            Signed in via DriveThruRPG — <strong>${model.ownedPublications().size()}</strong> unlocked publication(s) active.
                        </p>
                    @else
                        <p class="text-muted mb-0">
                            You are browsing free-tier <strong>Core Rulebook</strong> content.
                            <a href="/login">Sign in with your DriveThruRPG key</a> to unlock purchased sourcebooks.
                        </p>
                    @endif
                </div>
                <div>
                    @if(model.nav().signedIn())
                        <a href="/logout" class="btn btn-outline-secondary btn-sm">
                            <i class="bi bi-box-arrow-right me-1" aria-hidden="true"></i>Sign Out
                        </a>
                    @else
                        <a href="/login" class="btn btn-primary btn-sm">
                            <i class="bi bi-key-fill me-1" aria-hidden="true"></i>Unlock My Books
                        </a>
                    @endif
                </div>
            </div>
            <div class="progress codex-progress" role="progressbar" aria-label="Library unlock progress"
                 aria-valuenow="${model.unlockedPercent()}" aria-valuemin="0" aria-valuemax="100"
                 style="height: 0.75rem;">
                <div class="progress-bar bg-warning" style="width: ${model.unlockedPercent()}%"></div>
            </div>
        </div>
    </section>

    @if(!model.missingPublications().isEmpty())
        <section aria-labelledby="missing-books-heading">
            <div class="d-flex justify-content-between align-items-center mb-3">
                <h2 id="missing-books-heading" class="h4 mb-0">
                    <i class="bi bi-book me-2" aria-hidden="true"></i>Available Sourcebooks
                </h2>
                <a href="/publications" class="btn btn-sm btn-link"><i class="bi bi-arrow-right me-1" aria-hidden="true"></i>View all publications</a>
            </div>
            <div class="row row-cols-1 row-cols-sm-2 row-cols-md-3 row-cols-xl-4 g-3">
                @for(var pub : model.missingPublications())
                    @template.codex.fragments.publicationTile(pub = pub)
                @endfor
            </div>
        </section>
    @endif

    @if(!model.ownedPublications().isEmpty())
        <section class="mt-5" aria-labelledby="owned-books-heading">
            <h2 id="owned-books-heading" class="h4 mb-3">
                @if(model.nav().signedIn())
                    <i class="bi bi-bookmark-check me-2" aria-hidden="true"></i>Your Publications
                @else
                    <i class="bi bi-unlock me-2" aria-hidden="true"></i>Free Publications
                @endif
            </h2>
            <div class="row row-cols-1 row-cols-sm-2 row-cols-md-3 row-cols-xl-4 g-3">
                @for(var pub : model.ownedPublications())
                    @template.codex.fragments.publicationTile(pub = pub)
                @endfor
            </div>
        </section>
    @endif
    <script src="/js/publication-thumbnails.js" defer></script>
`)
