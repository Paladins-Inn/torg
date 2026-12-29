<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The page frame of Core Earth News (ADR-065), shared by the pages of the readers and of the editors: skip link,
     banner with the site name, the language bar, and the category navigation, one main landmark, and the footer. The
     body carries the faction as CSS class (cen-faction-<slug>) that selects the design tokens of cen.css; the default
     theme is neutral (concept accessability.adoc, WCAG 2.1 AA). The bar of the system information (ADR-059) stands
     above the banner and stays at the top of the screen while the page scrolls; without a message it is missing. Every message about a
     result or a state is a toast (ADR-024): an element with data-torg-message becomes one and stays as text without
     JavaScript. #cen-live is the one live region of the page, which announces the toasts and other short messages.

     frame    the model of the frame: texts, context path, title, faction, navigation, and language bar.
     content  the content of the main landmark.
     head     further elements of the head, for example the alternate links of an article; may be null.
     scripts  further scripts at the end of the body; may be null. --%>
@param de.paladinsinn.torg.cen.web.CenFrame frame
@param gg.jte.Content content
@param gg.jte.Content head = null
@param gg.jte.Content scripts = null

!{var t = frame.t();}
<!DOCTYPE html>
<html lang="${t.languageTag()}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${frame.title()} - ${t.text("cen.brand")}</title>
    <link rel="icon" href="${frame.ctx()}/favicon.ico" sizes="48x48">
    <link rel="icon" href="${frame.ctx()}/favicon.svg" type="image/svg+xml">
    <link rel="apple-touch-icon" href="${frame.ctx()}/apple-touch-icon.png">
    <link rel="manifest" href="${frame.ctx()}/manifest.webmanifest">
    <meta name="theme-color" content="#0B2B70">
    <link rel="stylesheet" href="${frame.ctx()}/webjars/bootstrap/dist/css/bootstrap.min.css">
    <link rel="stylesheet" href="${frame.ctx()}/webjars/bootstrap-icons/font/bootstrap-icons.min.css">
    <link rel="stylesheet" href="${frame.ctx()}/torg/css/messages.css">
    <link rel="stylesheet" href="${frame.ctx()}/torg/css/history.css">
    <link rel="stylesheet" href="${frame.ctx()}/torg/css/cookies.css">
    <link rel="stylesheet" href="${frame.ctx()}/css/cen.css">
    @if(head != null)${head}@endif
</head>
<body class="cen-body ${frame.themeClass()}">
<%-- The consent dialog lies modally over the page until the visitor has decided about the cookies (ADR-067). --%>
@template.torg.cookies.notice(text = de.paladinsinn.torg.core.i18n.consent.CookieTexts.forLocale(t.locale()))
<a class="cen-skip-link visually-hidden-focusable" href="#cen-main">${t.text("nav.skip")}</a>
<div id="cen-live" class="visually-hidden" role="status" aria-live="polite" aria-atomic="true"></div>
@template.torg.system-information.bar(bar = frame.bar(), label = t.text("system-information.title"),
    cssClass = "torg-system-information cen-system-information")
<header class="cen-banner">
    <div class="cen-masthead container-lg">
        <%-- The logo is the identity of the site and links to the main page of the faction. The banner is dark, so it
             shows the white wordmark; its alternative text is the name of the site, and the faction follows as text. --%>
        <a class="cen-brand" href="${frame.homeUrl()}">
            <img class="cen-brand-logo" src="${frame.ctx()}/brand/logo-dunkel.svg" alt="${t.text("cen.brand")}"
                 width="168" height="60">
            <span class="cen-brand-faction">${t.label("faction", frame.faction())}</span>
        </a>
        <%-- The language bar (ADR-044): plain links, so it works without JavaScript; the flags of torg-content
             (ADR-054) carry the name of the language in the language itself as text alternative. --%>
        <nav class="cen-language-bar" aria-label="${t.text("nav.language")}">
            <ul class="cen-language-list">
                @for(var language : frame.languages())
                    <li>
                        <a class="cen-language-link" href="${language.href()}" lang="${language.tag()}"
                           hreflang="${language.tag()}" aria-current="${language.current() ? "true" : null}">
                            @if(language.flagUrl() != null)
                                <img src="${language.flagUrl()}" alt="${language.label()}" width="32" height="24">
                            @else
                                ${language.label()}
                            @endif
                        </a>
                    </li>
                @endfor
            </ul>
        </nav>
        @if(frame.account() != null)
            <div class="cen-banner-actions">@template.cen.fragments.accountMenu(account = frame.account(), t = t)</div>
        @endif
    </div>
    <nav class="cen-category-nav" aria-label="${t.text("nav.categories")}">
        <ul class="cen-category-list container-lg">
            @for(var category : frame.categories())
                <li><a class="cen-category-link" href="${category.href()}" aria-current="${category.current() ? "page" : null}">${category.label()}</a></li>
            @endfor
        </ul>
    </nav>
</header>
@template.torg.messages.toastRegion(id = "cen-toasts", storageKey = de.paladinsinn.torg.cen.web.AccountMenus.MESSAGES,
    history = frame.account() != null, owner = frame.account() != null ? frame.account().historyOwner() : null,
    text = de.paladinsinn.torg.core.content.message.MessageTexts.forLocale(t.locale()), live = "cen-live", main = "cen-main")
<main id="cen-main" class="cen-main container-lg" tabindex="-1">
    ${content}
</main>
@template.cen.layout.footer(frame = frame)
<%-- The time zone of the browser for the dates of anonymous readers (torg-i18n, ADR-044). --%>
<script src="${frame.ctx()}/torg/js/time-zone.js" defer></script>
<script src="${frame.ctx()}/webjars/bootstrap/dist/js/bootstrap.bundle.min.js" defer></script>
<script src="${frame.ctx()}/torg/js/messages.js" defer></script>
@if(scripts != null)${scripts}@endif
</body>
</html>
