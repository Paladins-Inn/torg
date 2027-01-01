<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A news article in the shared article fragment of torg-content (ADR-054, ADR-065): the breadcrumb back to the main
     page of the faction, the headline as the one h1, the notice of another language, and the content with the title
     image, the kind, the Core Earth Date, the release date, the teaser, and the text with its images and its links to the DCIS and the
     Torg Codex. The detail page and the preview of the editors share this fragment, so both show the same.

     The headline and the content carry the language of the shown variant (WCAG 3.1.2). The title image shows the region
     of its focal point or frame (ADR-042) with the alternative text of the variant, which is empty for a decorative
     image. The images in the text keep the alternative text of the Markdown. Teaser and text are sanitised HTML
     (constitution VI). --%>
@param de.paladinsinn.torg.cen.web.ArticlePage page

!{var t = page.frame().t();}
!{var article = page.article();}
<%-- The basic EU icon of AI-generated content beside the headline, outside every overlay (ADR-071); the file is the
     unchanged icon of the European Commission. --%>
!{var titleAddon = article.aiLabel() == null ? null : (gg.jte.Content) @`<span class="cen-ai-label" lang="${t.languageTag()}"><img src="${article.aiLabel().src()}" alt="${article.aiLabel().alt()}" title="${article.aiLabel().alt()}" width="48" height="48"></span>`;}
@template.torg.articles.article(title = article.title(), homeLabel = t.text("article.home"),
    homeHref = article.homeHref(), articleClass = "cen-article", notice = article.notice(),
    contentLanguage = article.language(), languageLabel = t.text("nav.language"),
    flagBase = page.frame().ctx() + "/torg/flags", titleAddon = titleAddon, content = @`
    @if(article.image() != null)
        @template.torg.images.framedImage(rendition = article.image().rendition(), src = article.image().src(),
            alt = article.image().alt(), boxClass = "cen-article-image")
    @endif
    <p class="cen-teaser-meta" lang="${t.languageTag()}">
        <span class="cen-kind">${article.kind()}</span>
        @template.cen.fragments.dates(t = t, ced = article.ced(), cedIso = article.cedIso(), date = article.date(), dateIso = article.dateIso())
    </p>
    <div class="cen-article-teaser">$unsafe{article.teaserHtml()}</div>
    <div class="cen-article-text">$unsafe{article.textHtml()}</div>
    @if(article.authors() != null)
        <p class="cen-article-authors" lang="${t.languageTag()}">${article.authors()}</p>
    @endif
`)
