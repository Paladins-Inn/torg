<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A file-based article (ADR-054), for example the imprint or the article about, in the shared article fragment of
     torg-content: the alternate links in the head, the language flags of the article, and the notice of another
     language. The content is sanitised HTML of the Markdown renderer of torg-content (constitution VI). --%>
@param de.paladinsinn.torg.cen.web.InfoArticlePage page

!{var t = page.frame().t();}
@template.cen.layout.page(frame = page.frame(), head = @`@template.torg.articles.alternates(languages = page.languages())`, content = @`
    @template.torg.articles.article(title = page.frame().title(), homeLabel = t.text("article.home"),
        homeHref = page.frame().homeUrl(), articleClass = "cen-article", languages = page.languages(),
        notice = page.notice(), contentLanguage = page.language(), languageLabel = t.text("nav.language"),
        flagBase = page.frame().ctx() + "/torg/flags", content = @`$unsafe{page.html()}`)
`)
