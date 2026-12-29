<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The question before the deletion of articles (ADR-065). The form sends the state and the notice that this page shows about
     each article: an article that changed in the meantime stays. The page works without JavaScript. --%>
@param de.paladinsinn.torg.cen.web.editor.DeleteArticlesPage page

!{var frame = page.frame();}
!{var t = frame.page().t();}
@template.cen.layout.page(frame = frame.page(), content = @`
    <h1 class="cen-page-title">${frame.page().title()}</h1>
    @if(page.published() != null)
        <p class="cen-alert" id="cen-delete-published"><i class="bi bi-exclamation-triangle-fill me-1" aria-hidden="true"></i>${page.published()}</p>
    @endif
    @if(page.missing() != null)
        <p class="cen-info">${page.missing()}</p>
    @endif
    <p>${t.text("editor.delete.text")}</p>
    <form method="post" action="${page.action()}">
        <input type="hidden" name="${frame.csrfName()}" value="${frame.csrfToken()}">
        @for(var parameter : page.parameters().entrySet())
            <input type="hidden" name="${parameter.getKey()}" value="${parameter.getValue()}">
        @endfor
        <ul class="cen-delete-list">
            @for(var entry : page.entries())
                <li><input type="hidden" name="article" value="${entry.value()}">
                    <span class="cen-delete-title" lang="en">${entry.title()}</span>
                    <span class="cen-delete-facts">${entry.kind()} · ${entry.state()}</span>
                    @if(entry.notice() != null)
                        <span class="cen-notice"><i class="bi bi-exclamation-triangle-fill" aria-hidden="true"></i> ${entry.notice()}</span>
                    @endif
                </li>
            @endfor
        </ul>
        <div class="cen-button-row cen-delete-bar">
            <button type="submit" class="btn cen-button-danger" id="cen-delete-confirm"><i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("editor.delete.confirm")}</button>
            <a class="btn cen-button" id="cen-delete-cancel" href="${page.cancelUrl()}"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>${t.text("editor.delete.cancel")}</a>
        </div>
    </form>
`)
