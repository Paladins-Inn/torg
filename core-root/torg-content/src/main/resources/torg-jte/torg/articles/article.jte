<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- Shared article fragment (ADR-054): breadcrumb, title, and the already sanitised content. The application page
     supplies its layout, the labels, and the content, because layouts and rendering differ. --%>
@param String title
@param String homeLabel
@param String homeHref
@param gg.jte.Content content
@param String articleClass = "torg-article"
@param java.util.List<de.paladinsinn.torg.core.content.article.ArticleLanguage> languages = java.util.List.of()
@param String languageLabel = "Language"
@param String flagBase = "/torg/flags"
@param String notice = null

<nav aria-label="breadcrumb" class="mb-3">
    <ol class="breadcrumb small mb-0">
        <li class="breadcrumb-item"><a href="${homeHref}">${homeLabel}</a></li>
        <li class="breadcrumb-item active" aria-current="page">${title}</li>
    </ol>
</nav>

<article class="${articleClass} card border-0 shadow-sm mb-4">
    <div class="card-body p-4">
        <header class="pb-3 mb-4 border-bottom d-flex align-items-start justify-content-between gap-3">
            <h1 class="h2 mb-0">${title}</h1>
            @if(languages.size() > 1)
                <nav class="d-flex align-items-center gap-2 flex-shrink-0" aria-label="${languageLabel}">
                    @for(var language : languages)
                        <a class="torg-article-language${language.current() ? " active" : ""}" href="${language.href()}"
                           lang="${language.tag()}" hreflang="${language.tag()}" title="${language.label()}" aria-current="${language.current() ? "true" : null}">
                            @if(language.flag() != null)
                                <img src="${flagBase}/${language.flag()}" alt="${language.label()}" width="32" height="24"
                                     class="d-block rounded-1 border${language.current() ? " border-2 border-primary" : ""}">
                            @else
                                ${language.label()}
                            @endif
                        </a>
                    @endfor
                </nav>
            @endif
        </header>
        @if(notice != null)
            <div class="torg-article-notice d-flex align-items-center gap-2 rounded px-3 py-2 mb-3" role="status">
                <i class="bi bi-info-circle flex-shrink-0" aria-hidden="true"></i>
                <span>${notice}</span>
            </div>
        @endif
        ${content}
    </div>
</article>
