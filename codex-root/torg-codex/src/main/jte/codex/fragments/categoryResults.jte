<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.codex.domain.catalog.CatalogArea
@import de.paladinsinn.torg.codex.domain.catalog.ColumnDescriptor.CellKind

@param de.paladinsinn.torg.codex.web.codex.model.TableViewModel model

!{var pagination = model.pagination();}
!{var resultAnnouncement = model.matchingCount() == 0
        ? "No matching entries found for the selected criteria."
        : pagination != null
                ? "Showing " + pagination.from() + " to " + pagination.to() + " of " + model.matchingCount()
                        + " accessible " + model.area().displayName().toLowerCase() + "."
                : "Showing " + model.matchingCount() + " of " + model.totalAccessibleCount()
                        + " accessible " + model.area().displayName().toLowerCase() + ".";}

<div class="card shadow-sm" data-announce="${resultAnnouncement}">
    <div class="card-header d-flex flex-wrap justify-content-between align-items-center gap-2 py-2">
        <div class="d-flex flex-wrap align-items-center gap-2 small text-muted">
            <%-- The focus target after an HTMX swap whose control is gone, for example the link to the next page on the
                 last page (A11Y-18). --%>
            <span id="catalog-summary" tabindex="-1" data-catalog-focus>
                @if(pagination != null)
                    Showing <strong>${pagination.from()}&ndash;${pagination.to()}</strong> of
                    <strong>${model.matchingCount()}</strong>
                @else
                    Showing <strong>${model.matchingCount()}</strong> of <strong>${model.totalAccessibleCount()}</strong>
                @endif
                accessible ${model.area().displayName().toLowerCase()}
            </span>
            @if(model.publicationFilter() != null)
                <span class="badge text-bg-light border fw-normal">
                    @if(model.publicationFilter().unavailable())
                        Publication unavailable
                    @else
                        Publication: <strong>${model.publicationFilter().displayName()}</strong>
                    @endif
                </span>
                @if(model.filterPanel().clearPublicationUrl() != null)
                    <a href="${model.filterPanel().clearPublicationUrl()}" data-clear-publication
                       class="text-decoration-none">
                        <i class="bi bi-x-circle me-1" aria-hidden="true"></i>Clear publication
                    </a>
                @endif
            @endif
        </div>
        @if(model.filterPanel().hasActiveFilters())
            <a href="${model.basePath()}" class="small text-decoration-none">
                <i class="bi bi-x-circle me-1" aria-hidden="true"></i>Clear active filters
            </a>
        @endif
    </div>

    @if(model.area() == CatalogArea.PUBLICATION)
        <div class="card-body">
            @if(model.publicationCards().isEmpty())
                <div class="text-center py-5 text-muted">
                    <i class="bi bi-inbox fs-3 d-block mb-2" aria-hidden="true"></i>
                    <p class="mb-2">No matching entries found for the selected criteria.</p>
                    <a href="${model.basePath()}" class="btn btn-sm btn-outline-secondary">
                        <i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>Reset filters
                    </a>
                </div>
            @else
                <div class="row row-cols-1 row-cols-sm-2 row-cols-md-3 row-cols-xl-4 g-3">
                    @for(var pub : model.publicationCards())
                        @template.codex.fragments.publicationTile(pub = pub)
                    @endfor
                </div>
            @endif
        </div>
    @else
        <div class="table-responsive">
            <table class="table table-striped table-hover align-middle codex-table mb-0">
                <thead>
                <tr>
                    @for(var col : model.headers())
                        @if(col.sortable())
                            <th scope="col" aria-sort="${col.activeSort() ? (col.ascending() ? "ascending" : "descending") : "none"}">
                                <%-- The stable id keeps the focus on the link after the HTMX swap (A11Y-18). --%>
                                <a href="${col.sortUrl()}" id="catalog-sort-${col.key()}"
                                   hx-get="${col.sortUrl()}"
                                   hx-target="#catalog-results"
                                   hx-push-url="true"
                                   class="link-dark text-decoration-none d-inline-flex align-items-center gap-1">
                                    <span>${col.label()}</span>
                                    @if(col.activeSort())
                                        <i class="bi ${col.ascending() ? "bi-sort-alpha-down" : "bi-sort-alpha-up"} codex-sort-icon" aria-hidden="true"></i>
                                    @else
                                        <i class="bi bi-arrow-down-up codex-sort-icon small" aria-hidden="true"></i>
                                    @endif
                                </a>
                            </th>
                        @else
                            <th scope="col">
                                <span>${col.label()}</span>
                            </th>
                        @endif
                    @endfor
                </tr>
                </thead>
                <tbody>
                @if(model.rows().isEmpty())
                    <tr>
                        <td colspan="${model.headers().size()}" class="text-center py-5 text-muted">
                            <i class="bi bi-inbox fs-3 d-block mb-2" aria-hidden="true"></i>
                            <p class="mb-2">No matching entries found for the selected criteria.</p>
                            <a href="${model.basePath()}" class="btn btn-sm btn-outline-secondary">
                                <i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>Reset filters
                            </a>
                        </td>
                    </tr>
                @else
                    @for(var row : model.rows())
                        <tr>
                            !{var entryName = row.primaryText();}
                            @for(var cell : row.cells())
                                <td>
                                    @if(cell.kind() == CellKind.PRIMARY_LINK)
                                        <a href="${cell.href()}" class="fw-semibold text-decoration-none">${cell.text()}</a>
                                    @elseif(cell.kind() == CellKind.MARKUP)
                                        @template.codex.fragments.richText(content = cell.markupValue())
                                    @elseif(cell.kind() == CellKind.CLEARANCE_BADGE)
                                        @if(!cell.text().isEmpty())
                                            <span class="badge text-bg-dark clearance-badge"><span aria-hidden="true">${cell.text()}</span><span class="visually-hidden">${cell.clearanceName()}</span></span>
                                        @endif
                                    @elseif(cell.kind() == CellKind.COSM_BADGES)
                                        @for(var badge : cell.cosmBadges())
                                            <a href="/cosms/${badge.slug()}" class="${badge.cssClass()} text-decoration-none me-1">${badge.label()}</a>
                                        @endfor
                                    @elseif(cell.kind() == CellKind.GROUP_BADGE)
                                        @if(!cell.text().isEmpty())
                                            <span class="badge text-bg-secondary">${cell.text()}</span>
                                        @endif
                                    @elseif(cell.kind() == CellKind.BOOLEAN_FLAG)
                                        @if(!cell.text().isEmpty())
                                            <span class="badge text-bg-warning"><i class="bi bi-check-lg" aria-hidden="true"></i><span class="visually-hidden">${cell.text()}</span></span>
                                        @endif
                                    @elseif(cell.kind() == CellKind.EXTERNAL_LINK)
                                        @if(!cell.href().isEmpty())
                                            <a href="${cell.href()}" target="_blank" rel="noopener noreferrer"
                                               class="btn btn-sm btn-outline-primary py-0 px-2">
                                                <i class="bi bi-box-arrow-up-right me-1" aria-hidden="true"></i>${cell.text()}<span
                                                        class="visually-hidden">: ${entryName} on DriveThruRPG (opens in a new tab)</span>
                                            </a>
                                        @endif
                                    @elseif(cell.kind() == CellKind.DOWNLOAD_LINK)
                                        @if(!cell.href().isEmpty())
                                            <a href="${cell.href()}" download
                                               class="btn btn-sm btn-outline-secondary py-0 px-2">
                                                <i class="bi bi-download me-1" aria-hidden="true"></i>${cell.text()}
                                            </a>
                                        @else
                                            <span class="text-muted small"><i class="bi bi-lock-fill me-1" aria-hidden="true"></i>Locked</span>
                                        @endif
                                    @else
                                        ${cell.text()}
                                    @endif
                                </td>
                            @endfor
                        </tr>
                    @endfor
                @endif
                </tbody>
            </table>
        </div>
    @endif
    @if(pagination != null)
        @template.codex.fragments.pagination(pagination = pagination)
    @endif
</div>
