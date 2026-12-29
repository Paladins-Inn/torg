<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.DetailViewModel model

@template.codex.layout.page(title = model.header().name(), nav = model.nav(), content = @`
    !{var isPublication = model.area() == de.paladinsinn.torg.codex.domain.catalog.CatalogArea.PUBLICATION;}
    @if(isPublication)
        <div hx-history="false">
    @endif
    <nav aria-label="breadcrumb" class="mb-3">
        <ol class="breadcrumb small mb-0">
            <li class="breadcrumb-item"><a href="/">Home</a></li>
            <li class="breadcrumb-item"><a href="${model.area().canonicalPath()}">${model.area().displayName()}</a></li>
            <li class="breadcrumb-item active" aria-current="page">${model.header().name()}</li>
        </ol>
    </nav>

    <header class="pb-3 mb-4 border-bottom">
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-3">
            <h1 class="h2 mb-0">${model.header().name()}</h1>
            <div class="d-flex flex-wrap align-items-center gap-2">
                @if(model.editUrl() != null)
                    <a class="btn btn-sm btn-outline-secondary" href="${model.editUrl()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>Edit</a>
                @endif
                @template.codex.fragments.badges(
                    cosms = model.header().cosms(),
                    clearanceSymbol = model.header().clearanceSymbol(),
                    clearanceName = model.header().clearanceName()
                )
            </div>
        </div>
        @if(!model.tags().isEmpty())
            <ul class="list-inline mb-3 codex-tags" aria-label="Tags">
                @for(var tag : model.tags())
                    <li class="list-inline-item">
                        <a class="badge rounded-pill text-bg-secondary text-decoration-none" href="${tag.href()}">
                            <i class="bi bi-tag me-1" aria-hidden="true"></i>${tag.label()}
                        </a>
                    </li>
                @endfor
            </ul>
        @endif
        @if(isPublication)
            <div class="d-flex flex-column flex-lg-row justify-content-lg-between align-items-start gap-3">
                @template.codex.fragments.publicationThumbnail(
                    url = model.thumbnailUrl(),
                    fallbackUrl = model.thumbnailFallbackUrl(),
                    alt = "",
                    extraClass = "flex-shrink-0"
                )
                @if(!model.attributeGroups().isEmpty())
                    <div class="d-flex flex-wrap justify-content-lg-end gap-3 flex-grow-1">
                        @for(var group : model.attributeGroups())
                            @template.codex.fragments.attributeGroupCard(group = group, extraClass = "flex-grow-1")
                        @endfor
                    </div>
                @endif
            </div>
        @endif
    </header>

    <div class="row g-4">
        <div class="${(!isPublication && !model.attributeGroups().isEmpty()) ? "col-12 col-lg-8" : "col-12"}">
            @for(var prose : model.proseSections())
                <section class="card border-0 shadow-sm mb-3">
                    <div class="card-body">
                        @if(prose.title() != null && !prose.title().isEmpty())
                            <h2 class="h5 card-title mb-3">${prose.title()}</h2>
                        @endif
                        @template.codex.fragments.richText(content = prose.content())
                    </div>
                </section>
            @endfor

            @for(var embedded : model.embeddedGroups().entrySet())
                <section class="card border-0 shadow-sm mb-3">
                    <div class="card-header fw-semibold">${embedded.getKey()}</div>
                    <ul class="list-group list-group-flush">
                        @for(var ref : embedded.getValue())
                            <li class="list-group-item d-flex justify-content-between align-items-center">
                                <a href="${ref.detailPath()}" class="fw-medium text-decoration-none">${ref.name()}</a>
                                <span class="badge text-bg-light border">${ref.targetArea().singularName()}</span>
                            </li>
                        @endfor
                    </ul>
                </section>
            @endfor
        </div>

        @if(!isPublication && !model.attributeGroups().isEmpty())
            <aside class="col-12 col-lg-4">
                @for(var group : model.attributeGroups())
                    @template.codex.fragments.attributeGroupCard(group = group, extraClass = "mb-3")
                @endfor
            </aside>
        @endif
    </div>

    @if(model.members() != null)
        <section class="mt-4" aria-labelledby="member-table-heading">
            <h2 id="member-table-heading" class="h4 mb-3">
                <i class="bi ${model.members().area().icon()} me-2 text-primary" aria-hidden="true"></i>${model.members().area().displayName()}
            </h2>

            <div id="catalog-status" class="visually-hidden" role="status" aria-live="polite" aria-atomic="true"></div>

            @template.codex.fragments.filterPanel(filter = model.members().filterPanel())

            <div id="catalog-results">
                @template.codex.fragments.categoryResults(model = model.members())
            </div>
        </section>
    @endif

    @for(int galleryIndex = 0; galleryIndex < model.gallerySections().size(); galleryIndex++)
        !{var gallerySection = model.gallerySections().get(galleryIndex);}
        @template.codex.fragments.imageGallery(section = gallerySection, galleryId = String.valueOf(galleryIndex))
        @template.codex.fragments.imageLightbox(galleryId = String.valueOf(galleryIndex), title = gallerySection.title())
    @endfor

    @if(!model.contentTiles().isEmpty())
        <section class="mt-4" aria-labelledby="publication-content-heading">
            <h2 id="publication-content-heading" class="h4 mb-3">
                <i class="bi bi-grid-3x3-gap me-2" aria-hidden="true"></i>Content in this publication
            </h2>
            <div class="row row-cols-1 row-cols-sm-2 row-cols-md-3 row-cols-xl-4 g-3">
                @for(var tile : model.contentTiles())
                    @template.codex.fragments.categoryTile(
                        area = tile.area(),
                        count = tile.count(),
                        href = tile.href(),
                        ariaLabel = tile.ariaLabel()
                    )
                @endfor
            </div>
        </section>
    @endif

    @if(!model.deckGroups().isEmpty())
        <section class="mt-4" aria-labelledby="publication-decks-heading">
            <h2 id="publication-decks-heading" class="h4 mb-3">
                <i class="bi bi-collection-fill me-2" aria-hidden="true"></i>Card Decks
            </h2>
            @for(var group : model.deckGroups())
                <h3 class="h6 text-muted">${group.typeLabel()}</h3>
                <ul class="list-group list-group-flush mb-3">
                    @for(var deckLink : group.decks())
                        <li class="list-group-item d-flex justify-content-between align-items-center">
                            <a href="${deckLink.detailPath()}" class="fw-medium text-decoration-none">${deckLink.deckName()}</a>
                            <span class="badge text-bg-light border">${deckLink.cardCount()} cards</span>
                        </li>
                    @endfor
                </ul>
            @endfor
        </section>
    @endif

    @if(!model.publications().isEmpty())
        <footer class="mt-4 pt-3 border-top small text-muted">
            <i class="bi bi-book me-1" aria-hidden="true"></i>Source publication(s):
            @for(int i = 0; i < model.publications().size(); i++)
                !{var pub = model.publications().get(i);}
                @if(i > 0), @endif
                @if(pub.detailPath() != null)
                    <a href="${pub.detailPath()}" class="text-decoration-none">${pub.name()}</a>
                @else
                    <span>${pub.name()}</span>
                @endif
                @if(pub.storeUrl() != null)
                    (<a href="${pub.storeUrl()}" target="_blank" rel="noopener noreferrer">DriveThruRPG<span
                        class="visually-hidden">: ${pub.name()} (opens in a new tab)</span></a>)
                @endif
            @endfor
        </footer>
    @endif
    @if(isPublication)
        </div>
        <script src="/js/publication-thumbnails.js" defer></script>
    @endif
    @if(!model.gallerySections().isEmpty())
        <script src="/js/image-gallery.js" defer></script>
    @endif
`)
