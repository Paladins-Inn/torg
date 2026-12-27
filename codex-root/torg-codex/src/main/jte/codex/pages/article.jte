<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.ArticleViewModel model

@template.codex.layout.page(title = model.title(), nav = model.nav(), lang = model.language(), head = @`@template.torg.articles.alternates(languages = model.languages())`, content = @`
    @template.torg.articles.article(title = model.title(), homeLabel = "Home", homeHref = "/", articleClass = "codex-article", languages = model.languages(), notice = model.notice(),
        contentLanguage = model.language(), content = @`@template.codex.fragments.richText(content = model.content())`)
`)
