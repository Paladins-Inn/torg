<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- Passes the paging of a DCIS list and the localized labels to the shared pager of torg-content (ADR-054). It holds
     no markup of its own, so every list and tab of the DCIS pages the same way as the catalog of the Torg Codex. With
     an HTMX target, the links get ids derived from the target (<target>-pager-next and so on), so htmx keeps the focus
     on the used link after the swap (A11Y-18). The selector of the page size takes its id from the same target, so
     two pagers on a page never share an id; the Paging of the list holds the selector with the active size and the
     list state that the form repeats. When the choice "all" is cut at the largest page, the selector shows a note. --%>
@param de.paladinsinn.torg.dcis.web.model.Paging paging
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param String hxTarget = null
@param boolean hxPushUrl = false
@param String label = null
@param String previousLabel = null
@param String nextLabel = null

!{var targetId = hxTarget != null && hxTarget.startsWith("#") ? hxTarget.substring(1) : null;}
!{var sizes = paging.sizes();}
!{var options = new java.util.LinkedHashMap<String, String>();}
!{java.util.List<java.util.Map.Entry<String, String>> state = new java.util.ArrayList<>();}
@if(paging.offersSizes())
    !{state.addAll(sizes.state().entrySet());}
    @for(var value : de.paladinsinn.torg.core.application.paging.PageSize.VALUES)
        !{options.put(value, de.paladinsinn.torg.core.application.paging.PageSize.ALL.equals(value) ? t.text("list.size.all") : value);}
    @endfor
@endif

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
    controlId = targetId != null ? targetId + "-pager" : null,
    cssClass = "torg-pager d-flex flex-wrap justify-content-between align-items-center gap-2 mt-4",
    sizeOptions = options, selectedSize = sizes == null ? null : sizes.size().value(), sizeAction = paging.sizeAction(),
    stateParams = state, sizeLabel = t.text("list.size.label"), applyLabel = t.text("list.size.apply"),
    sizeNote = sizes != null && sizes.isCut() ? t.text("list.size.capped", de.paladinsinn.torg.core.application.paging.PageSize.MAX_LIMIT) : null)
