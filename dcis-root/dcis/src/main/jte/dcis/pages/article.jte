<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.ArticleView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = view.title(), content = @`
    @template.torg.articles.article(title = view.title(), homeLabel = t.text("article.home"), homeHref = view.frame().ctx() + "/", articleClass = "dcis-article", content = @`$unsafe{view.html()}`)
`)
