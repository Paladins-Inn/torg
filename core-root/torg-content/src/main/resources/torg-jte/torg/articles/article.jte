<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- Shared article fragment (ADR-054): breadcrumb, title, and the already sanitised content. The application page
     supplies its layout, the labels, and the content, because layouts and rendering differ. --%>
@param String title
@param String homeLabel
@param String homeHref
@param gg.jte.Content content
@param String articleClass = "torg-article"

<nav aria-label="breadcrumb" class="mb-3">
    <ol class="breadcrumb small mb-0">
        <li class="breadcrumb-item"><a href="${homeHref}">${homeLabel}</a></li>
        <li class="breadcrumb-item active" aria-current="page">${title}</li>
    </ol>
</nav>

<article class="${articleClass} card border-0 shadow-sm mb-4">
    <div class="card-body p-4">
        <header class="pb-3 mb-4 border-bottom">
            <h1 class="h2 mb-0">${title}</h1>
        </header>
        ${content}
    </div>
</article>
