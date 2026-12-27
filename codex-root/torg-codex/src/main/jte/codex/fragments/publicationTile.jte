<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.HomeViewModel.PublicationCard pub

<div class="col">
    <div class="card h-100 shadow-sm publication-tile">
        <div class="card-body d-flex flex-column">
            <div class="d-flex justify-content-between align-items-center gap-2 mb-2">
                @if(pub.publisher() != null)
                    <span class="publication-tile-logo ${pub.logoClass()}" role="img"
                          aria-label="${pub.logoAlt()}" title="${pub.logoAlt()}"></span>
                @else
                    <span></span>
                @endif
                @if(pub.owned())
                    <span class="badge text-bg-success publication-owned-marker">
                        <i class="bi bi-check-circle-fill me-1" aria-hidden="true"></i>Owned
                    </span>
                @endif
            </div>
            @if(pub.detailPath() != null)
                <a href="${pub.detailPath()}"
                   aria-labelledby="pub-title-${pub.codexId()}"
                   class="text-decoration-none d-block publication-card-link">
                    @template.codex.fragments.publicationThumbnail(
                        url = pub.thumbnailUrl(),
                        fallbackUrl = pub.thumbnailFallbackUrl(),
                        alt = pub.name(),
                        extraClass = "mb-3 mx-auto"
                    )
                    <h3 id="pub-title-${pub.codexId()}" class="h6 card-title mb-1">${pub.name()}</h3>
                </a>
            @else
                <div class="d-block">
                    @template.codex.fragments.publicationThumbnail(
                        url = pub.thumbnailUrl(),
                        fallbackUrl = pub.thumbnailFallbackUrl(),
                        alt = pub.name(),
                        extraClass = "mb-3 mx-auto"
                    )
                    <h3 id="pub-title-${pub.codexId()}" class="h6 card-title mb-1">${pub.name()}</h3>
                </div>
            @endif
            @if(pub.publisher() != null)
                <div class="small text-muted mb-3">${pub.publisher()}</div>
            @endif
            @if(pub.storeUrl() != null)
                <div class="mt-auto">
                    <a href="${pub.storeUrl()}" target="_blank" rel="noopener noreferrer"
                       class="btn btn-sm btn-outline-primary w-100">
                        <%-- Each tile has a store link, so its name holds the publication and the new tab (A11Y-28). --%>
                        <i class="bi bi-box-arrow-up-right me-1" aria-hidden="true"></i>DriveThruRPG<span
                            class="visually-hidden">: ${pub.name()} (opens in a new tab)</span>
                    </a>
                </div>
            @endif
        </div>
    </div>
</div>
