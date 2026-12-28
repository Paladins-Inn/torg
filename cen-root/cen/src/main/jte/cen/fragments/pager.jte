<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The shared pager of torg-content (ADR-054) with the texts and the look of CEN; nothing for a single page.

     t       the texts.
     paging  the pages and their addresses. --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param de.paladinsinn.torg.core.content.paging.PagerLinks paging

@if(paging.pages() > 1)
    @template.torg.paging.pager(page = paging.page(), pages = paging.pages(), links = paging.links(),
        firstUrl = paging.firstUrl(), previousUrl = paging.previousUrl(), nextUrl = paging.nextUrl(),
        lastUrl = paging.lastUrl(), summary = @`${t.text("list.page-of", paging.page(), paging.pages())}`,
        label = t.text("list.paging"), firstLabel = t.text("list.first"), previousLabel = t.text("list.previous"),
        nextLabel = t.text("list.next"), lastLabel = t.text("list.last"),
        pageLabel = t.text("list.page-of", "{0}", "{1}"),
        cssClass = "cen-pager d-flex flex-wrap justify-content-between align-items-center gap-2")
@endif
