<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The explanation of all cookies and the choice (ADR-067), in the consent dialog and in the tab of the user profile.
     The form needs no CSRF token, because a token would create a session for an anonymous visitor. --%>
@import de.paladinsinn.torg.core.i18n.consent.CookieConsentView
@param CookieConsentView view
@param java.util.function.UnaryOperator<String> text
@param String prefix
@param String returnTo = null

<form class="torg-cookies-form" method="post" action="${view.action()}">
    @if(returnTo != null)
        <input type="hidden" name="returnTo" value="${returnTo}">
    @endif
    <div class="torg-cookies-body">
        <p>${text.apply("intro")} ${text.apply("browser-only")}</p>
        <h3>${text.apply("optional.title")}</h3>
        <p>${text.apply("optional.intro")}</p>
        <ul class="torg-cookies-list">
            @for(var key : java.util.List.of("language", "time-zone"))
                <li>
                    <div class="torg-cookies-name">
                        <label for="${prefix}-${key}"><strong>${text.apply(key + ".title")}</strong></label>
                        <span class="form-check form-switch">
                            <input class="form-check-input" type="checkbox" role="switch" id="${prefix}-${key}" name="${key}" value="true"
                                   aria-describedby="${prefix}-${key}-purpose" checked="${key.equals("language") ? view.consent().language() : view.consent().timeZone()}">
                        </span>
                    </div>
                    <p id="${prefix}-${key}-purpose">${text.apply(key + ".purpose")}</p>
                    <p class="torg-cookies-meta"><code>${text.apply(key + ".name")}</code> · ${text.apply(key + ".duration")}</p>
                </li>
            @endfor
        </ul>
        <h3>${text.apply("necessary.title")}</h3>
        <p>${text.apply("necessary.intro")}</p>
        <ul class="torg-cookies-list">
            @for(var key : java.util.List.of("session", "consent", "messages"))
                <li>
                    <div class="torg-cookies-name"><strong>${text.apply(key + ".title")}</strong>
                        <span class="torg-cookies-always">${text.apply("always")}</span></div>
                    <p>${text.apply(key + ".purpose")}</p>
                    <p class="torg-cookies-meta"><code>${text.apply(key + ".name")}</code> · ${text.apply(key + ".duration")}</p>
                </li>
            @endfor
        </ul>
    </div>
    <div class="torg-cookies-actions">
        <button class="torg-cookies-button torg-cookies-button-main" type="submit" name="choice" value="necessary"><i class="bi bi-shield-check me-1" aria-hidden="true"></i>${text.apply("action.necessary")}</button>
        <button class="torg-cookies-button" type="submit" name="choice" value="selection"><i class="bi bi-check-lg me-1" aria-hidden="true"></i>${text.apply("action.selection")}</button>
        <button class="torg-cookies-button torg-cookies-button-main" type="submit" name="choice" value="all"><i class="bi bi-check2-all me-1" aria-hidden="true"></i>${text.apply("action.all")}</button>
    </div>
</form>
