<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension

@param de.paladinsinn.torg.codex.web.codex.model.FilterPanelViewModel filter

<form id="catalog-filter-form"
      class="card shadow-sm mb-4"
      action="${filter.actionPath()}"
      method="get"
      hx-get="${filter.actionPath()}"
      hx-target="#catalog-results"
      hx-push-url="true"
      hx-indicator="#catalog-loading"
      hx-trigger="change, submit">
    <input type="hidden" name="sort" value="${filter.sortKey()}">
    <input type="hidden" name="dir" value="${filter.sortDir()}">
    @if(filter.publicationParam() != null)
        <input type="hidden" name="publication" value="${filter.publicationParam()}">
    @endif

    <div class="card-body">
        <div class="row g-3 align-items-end">
            <div class="col-12 col-md-6 col-lg-5">
                <label for="filter-q" class="form-label small fw-semibold mb-1">
                    <i class="bi bi-search me-1" aria-hidden="true"></i>Search by Name
                </label>
                <input id="filter-q"
                       type="search"
                       name="q"
                       value="${filter.searchQuery()}"
                       class="form-control form-control-sm"
                       placeholder="Type to filter entries..."
                       hx-get="${filter.actionPath()}"
                       hx-target="#catalog-results"
                       hx-include="#catalog-filter-form"
                       hx-push-url="true"
                       hx-indicator="#catalog-loading"
                       hx-trigger="input changed delay:200ms, search">
            </div>

            <div class="col-auto ms-auto d-flex align-items-center gap-2">
                <span id="catalog-loading" class="htmx-indicator spinner-border spinner-border-sm text-primary"
                      role="status" aria-label="Loading"></span>
                <noscript>
                    <button type="submit" class="btn btn-sm btn-primary"><i class="bi bi-funnel me-1" aria-hidden="true"></i>Apply</button>
                </noscript>
                <a href="${filter.actionPath()}" class="btn btn-sm btn-outline-secondary">
                    <i class="bi bi-arrow-counterclockwise me-1" aria-hidden="true"></i>Reset
                </a>
            </div>
        </div>

        @if(filter.hasFacets())
            <details id="catalog-filter-facets" class="codex-filter-facets mt-3" open="${filter.activeFacetCount() > 0}">
                <summary class="codex-filter-summary small fw-semibold">
                    <i class="bi bi-funnel" aria-hidden="true"></i>Filters
                    @template.codex.fragments.filterCount(count = filter.activeFacetCount())
                    <i class="bi bi-chevron-down codex-filter-chevron" aria-hidden="true"></i>
                </summary>

                <%-- Each group of check boxes is a fieldset with a legend (A11Y-27). --%>
                <div class="row g-3 pt-3">
                    @for(var group : filter.groupingFacets())
                        @if(group.dimension() == GroupingDimension.CLEARANCE && group.options().size() <= 6)
                            @template.codex.fragments.facetCheckboxes(group = group)
                        @endif
                    @endfor

                    @if(!filter.cosms().isEmpty())
                        <fieldset class="col-12 col-md-6" data-facet="cosm">
                            <legend class="small fw-semibold mb-1">Cosm</legend>
                            <div class="d-flex flex-wrap gap-2">
                                @for(var cosm : filter.cosms())
                                    !{var badge = de.paladinsinn.torg.codex.web.codex.model.CosmBadgeViewModel.of(cosm.key(), cosm.label());}
                                    <div class="form-check form-check-inline mb-0">
                                        <input class="form-check-input"
                                               type="checkbox"
                                               id="chk-cosm-${cosm.key()}"
                                               name="cosm"
                                               value="${cosm.key()}"
                                               checked="${cosm.selected()}">
                                        <label class="form-check-label small" for="chk-cosm-${cosm.key()}">
                                            <span class="${badge.cssClass()}">${badge.label()}</span>
                                        </label>
                                    </div>
                                @endfor
                            </div>
                        </fieldset>
                    @endif

                    @for(var group : filter.groupingFacets())
                        @if(group.dimension() != GroupingDimension.CLEARANCE && group.options().size() <= 6)
                            @template.codex.fragments.facetCheckboxes(group = group)
                        @endif
                    @endfor

                    @if(!filter.tags().isEmpty() && filter.tags().size() <= 6)
                        <fieldset class="col-12 col-md-6" data-facet="tag">
                            <legend class="small fw-semibold mb-1">Tag</legend>
                            <div class="d-flex flex-wrap gap-2">
                                @for(var opt : filter.tags())
                                    <div class="form-check form-check-inline mb-0">
                                        <input class="form-check-input" type="checkbox" id="chk-tag-${opt.key()}"
                                               name="tag" value="${opt.key()}" checked="${opt.selected()}">
                                        <label class="form-check-label small" for="chk-tag-${opt.key()}">${opt.label()}</label>
                                    </div>
                                @endfor
                            </div>
                        </fieldset>
                    @endif

                    @for(var group : filter.groupingFacets())
                        @if(group.options().size() > 6)
                            <div class="col-12 col-sm-6 col-md-3" data-facet="${group.dimension().getTag()}">
                                <label for="facet-${group.dimension().getTag()}" class="form-label small fw-semibold mb-1">
                                    ${group.label()}
                                </label>
                                <select id="facet-${group.dimension().getTag()}"
                                        name="${group.queryParam()}"
                                        class="form-select form-select-sm">
                                    <option value="">All ${group.label()}s</option>
                                    @for(var opt : group.options())
                                        <option value="${opt.key()}" selected="${opt.selected()}">${opt.label()}</option>
                                    @endfor
                                </select>
                            </div>
                        @endif
                    @endfor

                    @if(filter.tags().size() > 6)
                        <div class="col-12 col-sm-6 col-md-3" data-facet="tag">
                            <label for="facet-tag" class="form-label small fw-semibold mb-1">Tag</label>
                            <select id="facet-tag" name="tag" class="form-select form-select-sm">
                                <option value="">All tags</option>
                                @for(var opt : filter.tags())
                                    <option value="${opt.key()}" selected="${opt.selected()}">${opt.label()}</option>
                                @endfor
                            </select>
                        </div>
                    @endif
                </div>
            </details>
        @endif
    </div>
</form>
