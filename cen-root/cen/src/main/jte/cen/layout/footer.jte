<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The footer of Core Earth News (ADR-054, ADR-065): the imprint, the shared legal articles of torg-content,
     the cookie settings, the article about, and the changelog, in the order of every application. The links keep the faction, so the articles keep its design. A configured page with the
     state of the system (cen.status-url) opens in a new tab, and the link says so. --%>
@param de.paladinsinn.torg.cen.web.CenFrame frame

!{var t = frame.t();}
!{var query = "?faction=" + frame.faction();}
<footer class="cen-footer">
    <div class="container-lg">
        <nav aria-label="${t.text("footer.nav")}">
            <ul class="cen-footer-links">
                <li><a href="${frame.ctx()}/articles/imprint${query}">${t.text("footer.imprint")}</a></li>
                <li><a href="${frame.ctx()}/articles/terms-of-service${query}">${t.text("footer.terms")}</a></li>
                <li><a href="${frame.ctx()}/articles/data-protection${query}">${t.text("footer.privacy")}</a></li>
                <li><a href="${de.paladinsinn.torg.core.i18n.consent.CookieConsentView.settingsUrl()}">${t.text("footer.cookies")}</a></li>
                <li><a href="${frame.ctx()}/articles/about${query}">${t.text("footer.about")}</a></li>
                <li><a href="${frame.ctx()}/articles/changelog${query}">${t.text("footer.changelog")}</a></li>
                @if(frame.statusUrl() != null)
                    <li><a href="${frame.statusUrl()}" target="_blank" rel="noopener noreferrer">${t.text("footer.status")}<span class="visually-hidden"> ${t.text("footer.new-tab")}</span></a></li>
                @endif
            </ul>
        </nav>
        <p class="cen-footer-text">${t.text("footer.text")}</p>
        <p class="cen-footer-text">${t.text("footer.trademark")}</p>
    </div>
</footer>
