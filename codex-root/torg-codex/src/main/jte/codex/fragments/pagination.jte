<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The pagination bar below a catalog table: the shared pager of torg-content (ADR-054) with the texts, the HTMX target,
     and the page-size selector of the catalog. A table with one page shows the selector without the navigation, so the
     reader returns from "All" to a size. --%>
@param de.paladinsinn.torg.codex.web.codex.model.PaginationViewModel pagination

@template.torg.paging.pager(page = pagination.page(), pages = pagination.totalPages(), links = pagination.links(),
    firstUrl = pagination.firstUrl(), previousUrl = pagination.previousUrl(), nextUrl = pagination.nextUrl(),
    lastUrl = pagination.lastUrl(), navigation = pagination.totalPages() > 1,
    summary = @`Showing <strong>${pagination.from()}&ndash;${pagination.to()}</strong> of <strong>${pagination.total()}</strong>`,
    label = "Pagination", firstLabel = "First page", previousLabel = "Previous page", nextLabel = "Next page",
    lastLabel = "Last page", pageLabel = "Page {0} of {1}",
    hxTarget = "#catalog-results", hxPushUrl = true, id = "catalog-pagination", controlId = "catalog-pager",
    sizeOptions = pagination.sizes(), selectedSize = pagination.selectedSize(), sizeAction = pagination.actionPath(),
    stateParams = pagination.stateEntries(), sizeId = "catalog-page-size", sizeLabel = "Entries per page",
    applyLabel = "Apply")
