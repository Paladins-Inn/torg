<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.ArticleView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = view.title(), head = @`@template.torg.articles.alternates(languages = view.languages())`, content = @`
    @template.torg.articles.article(title = view.title(), homeLabel = t.text("article.home"), homeHref = view.frame().ctx() + "/", articleClass = "dcis-article", languages = view.languages(), notice = view.notice(), contentLanguage = view.language(), languageLabel = t.text("article.language"), flagBase = view.frame().ctx() + "/torg/flags", content = @`$unsafe{view.html()}`)
`)
