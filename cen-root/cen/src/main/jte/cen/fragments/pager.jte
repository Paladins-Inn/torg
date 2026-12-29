<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The shared pager of torg-content (ADR-054) with the texts and the look of CEN: the pages and the choice of the page size,
     a plain form with a button. Nothing for a list that fits on the smallest page: it needs neither.

     t         the texts.
     pager     the pages, their addresses, and the page size.
     cssClass  the classes of the bar. --%>
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param de.paladinsinn.torg.cen.web.ListPager pager
@param String cssClass = "cen-pager d-flex flex-wrap justify-content-between align-items-center gap-2"

@if(pager.sizes().isShown())
    !{var links = pager.links();}
    @template.torg.paging.pager(page = links.page(), pages = links.pages(), links = links.links(),
        firstUrl = links.firstUrl(), previousUrl = links.previousUrl(), nextUrl = links.nextUrl(),
        lastUrl = links.lastUrl(), summary = @`${t.text("list.page-of", links.page(), links.pages())}`,
        navigation = pager.several(), label = t.text("list.paging"), firstLabel = t.text("list.first"),
        previousLabel = t.text("list.previous"), nextLabel = t.text("list.next"), lastLabel = t.text("list.last"),
        pageLabel = t.text("list.page-of", "{0}", "{1}"), cssClass = cssClass, sizeOptions = pager.options(t),
        selectedSize = pager.sizes().size().value(), sizeAction = pager.action(), stateParams = pager.state(),
        sizeLabel = t.text("list.size"), applyLabel = t.text("list.size.apply"),
        sizeNote = pager.sizes().isCut() ? t.text("list.size.cut", de.paladinsinn.torg.core.application.paging.PageSize.MAX_LIMIT) : null)
@endif
