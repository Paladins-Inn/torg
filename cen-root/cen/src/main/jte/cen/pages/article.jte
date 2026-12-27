<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The detail page of a released article (ADR-065); the fragment articleBody.jte holds the article. --%>
@param de.paladinsinn.torg.cen.web.ArticlePage page

@template.cen.layout.page(frame = page.frame(), content = @`
    @template.cen.fragments.articleBody(page = page)
`)
