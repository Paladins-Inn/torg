<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- Passes the paging of a DCIS list and the localized labels to the shared pager of torg-content (ADR-054). It holds
     no markup of its own, so every list and tab of the DCIS pages the same way as the catalog of the Torg Codex. With
     an HTMX target, the links get ids derived from the target (<target>-pager-next and so on), so htmx keeps the focus
     on the used link after the swap (A11Y-18). --%>
@param de.paladinsinn.torg.dcis.web.model.Paging paging
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param String hxTarget = null
@param boolean hxPushUrl = false
@param String label = null
@param String previousLabel = null
@param String nextLabel = null

@template.torg.paging.pager(page = paging.page(), pages = paging.pages(), links = paging.links(),
    firstUrl = paging.firstUrl(), previousUrl = paging.previousUrl(), nextUrl = paging.nextUrl(),
    lastUrl = paging.lastUrl(),
    summary = @`${t.text("list.page-of", paging.page(), paging.pages())}`,
    navigation = paging.pages() > 1,
    label = label != null ? label : t.text("list.paging"),
    firstLabel = t.text("list.first"),
    previousLabel = previousLabel != null ? previousLabel : t.text("list.previous"),
    nextLabel = nextLabel != null ? nextLabel : t.text("list.next"),
    lastLabel = t.text("list.last"),
    pageLabel = t.text("list.page-of", "{0}", "{1}"),
    hxTarget = hxTarget, hxSwap = hxTarget != null ? "outerHTML" : null, hxPushUrl = hxPushUrl,
    controlId = hxTarget != null && hxTarget.startsWith("#") ? hxTarget.substring(1) + "-pager" : null,
    cssClass = "torg-pager d-flex flex-wrap justify-content-between align-items-center gap-2 mt-4")
