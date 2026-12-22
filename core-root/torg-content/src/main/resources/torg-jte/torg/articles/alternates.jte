<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- Alternate language versions of an article for the head of the page (ADR-054): one link for each language and
     x-default for the English default. The link of a language is the same page with the switch parameter lang. --%>
@param java.util.List<de.paladinsinn.torg.core.content.article.ArticleLanguage> languages

@if(languages.size() > 1)
    @for(var language : languages)
    <link rel="alternate" hreflang="${language.tag()}" href="${language.href()}">
    @endfor
    <link rel="alternate" hreflang="x-default" href="?lang=en">
@endif
