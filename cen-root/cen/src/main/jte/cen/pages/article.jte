<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The detail page of a released article (ADR-065); the fragment articleBody.jte holds the article.
     An editor of the faction of the article gets a button to the editing page; the preview of the editors has none. --%>
@param de.paladinsinn.torg.cen.web.ArticlePage page

@template.cen.layout.page(frame = page.frame(), content = @`
    @if(page.article().editHref() != null)
        <p class="cen-article-edit"><a class="btn cen-button" id="cen-article-edit" href="${page.article().editHref()}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${page.frame().t().text("article.edit")}</a></p>
    @endif
    @template.cen.fragments.articleBody(page = page)
`)
