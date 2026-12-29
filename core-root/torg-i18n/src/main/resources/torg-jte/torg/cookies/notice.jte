<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The consent dialog of torg-i18n (ADR-067) directly behind the start of the body. It lies modally over the page until
     the visitor has decided. The server renders it open, so it also covers the page without JavaScript; the script
     directly behind it makes it modal before the browser paints the page. The layout includes /torg/css/cookies.css.
     Without a request, as in template tests, it renders nothing. --%>
@import de.paladinsinn.torg.core.i18n.consent.CookieConsentView
@param java.util.function.UnaryOperator<String> text

!{var view = CookieConsentView.current();}
@if(view != null && view.open())
    <dialog class="torg-cookies" id="torg-cookies" open aria-labelledby="torg-cookies-title"
            closedby="${view.closable() ? "closerequest" : "none"}" data-closable="${view.closable() ? "true" : "false"}">
        <div class="torg-cookies-head">
            <h2 id="torg-cookies-title" tabindex="-1" autofocus>${text.apply("title")}</h2>
            @if(view.closable())
                <a class="torg-cookies-close" href="${view.returnTo()}" data-torg-cookies-close>${text.apply("close")}</a>
            @endif
        </div>
        @template.torg.cookies.settings(view = view, text = text, prefix = "torg-cookies-dialog")
        <p class="torg-cookies-legal">
            <a href="${view.context()}/articles/data-protection">${text.apply("privacy")}</a>
            <a href="${view.context()}/articles/imprint">${text.apply("imprint")}</a>
        </p>
    </dialog>
    <script src="${view.context()}/torg/js/cookies.js"></script>
@endif
