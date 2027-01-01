<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The article of a sent form does not exist any more, or the editor may not edit it (ADR-065). The page gives the sent
     text back, so the editor can copy it. --%>
@param de.paladinsinn.torg.cen.web.editor.GonePage page

!{var t = page.frame().t();}
!{var form = page.form();}
@template.cen.layout.page(frame = page.frame(), content = @`
    <h1 class="cen-page-title">${page.frame().title()}</h1>
    <%-- The text also explains the page, so it stays there beside the toast (ADR-024). --%>
    <div hidden data-torg-message="error" data-torg-message-title="${page.frame().title()}">${t.text("editor.gone.text")}</div>
    <p class="cen-alert">${t.text("editor.gone.text")}</p>
    @template.cen.fragments.storedText(t = t, prefix = "cen-sent",
        stored = new de.paladinsinn.torg.cen.web.editor.EditArticlePage.StoredText(form.language(), form.title(), form.teaser(), form.text()))
    @for(var draft : form.drafts().entrySet())
        <%-- The unsaved texts of the other languages (ADR-071). --%>
        @template.cen.fragments.storedText(t = t, prefix = "cen-sent-" + draft.getKey(),
            stored = new de.paladinsinn.torg.cen.web.editor.EditArticlePage.StoredText(draft.getKey(), draft.getValue().title(), draft.getValue().teaser(), draft.getValue().text()))
    @endfor
    <p class="mt-3"><a href="${page.workListUrl()}">${t.text("editor.nav.work-list")}</a></p>
`)
