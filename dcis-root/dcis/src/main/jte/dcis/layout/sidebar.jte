<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.dcis.web.model.Frame
@param de.paladinsinn.torg.dcis.web.model.Frame frame

!{var t = frame.t();}
<aside class="dcis-sidebar offcanvas-lg offcanvas-start d-flex flex-column" tabindex="-1"
       id="dcisSidebar" aria-labelledby="dcisSidebarLabel">
    <div class="offcanvas-header d-lg-none">
        <h2 class="offcanvas-title h6 mb-0" id="dcisSidebarLabel">${t.text("nav.title")}</h2>
        <button type="button" class="btn-close btn-close-white" data-bs-dismiss="offcanvas"
                data-bs-target="#dcisSidebar" aria-label="${t.text("nav.close")}"></button>
    </div>
    <div class="offcanvas-body d-flex flex-column flex-grow-1 p-3">
        @template.dcis.fragments.brand(brand = frame.brand(), cssClass = "dcis-brand d-none d-lg-flex mb-3", url = frame.homeUrl())

        <nav aria-label="${t.text("nav.main")}" class="flex-grow-1 overflow-y-auto">
            @if(frame.signedIn())
            <a class="nav-link fw-semibold py-2" href="${frame.url(Frame.NOTES_TO_OPERATIVES)}"><i class="bi bi-chat-left-text me-2" aria-hidden="true"></i>${t.text("nav.notes")}</a>
            @endif
            <a class="nav-link fw-semibold py-2" href="${frame.url(Frame.MISSIONS)}"><i class="bi bi-map me-2" aria-hidden="true"></i>${t.text("nav.missions")}</a>
            <%-- The decision points of the campaign (ADR-062): public; readers without a reading role see rated ones. --%>
            <a class="nav-link fw-semibold py-2" href="${frame.url(Frame.DECISION_POINTS)}"><i class="bi bi-signpost-split me-2" aria-hidden="true"></i>${t.text("nav.decisionPoints")}</a>
            @if(frame.signedIn())
            <a class="nav-link fw-semibold py-2" href="${frame.url(Frame.BRIEFINGS)}"><i class="bi bi-megaphone me-2" aria-hidden="true"></i>${t.text("nav.briefings")}</a>
            @endif
            <a class="nav-link fw-semibold py-2" href="${frame.listUrl()}"><i class="bi bi-person me-2" aria-hidden="true"></i>${t.text("nav.operators")}</a>
            <a class="nav-link fw-semibold py-2" href="${frame.factionListUrl()}"><i class="bi bi-flag me-2" aria-hidden="true"></i>${t.text("nav.factions")}</a>
            @if(frame.privileged())
            <%-- The campaign with the current Core Earth Date (ADR-062), for ORGA and ADMIN. --%>
            <a class="nav-link fw-semibold py-2" href="${frame.url(Frame.CAMPAIGN)}"><i class="bi bi-globe-americas me-2" aria-hidden="true"></i>${t.text("nav.campaign")}</a>
            @endif
            <%-- User profiles (ADR-056): the list is public; the own profile is the button with the name below. --%>
            <a class="nav-link fw-semibold py-2" href="${frame.url(Frame.USER_PROFILES)}"><i class="bi bi-person-vcard me-2" aria-hidden="true"></i>${t.text("nav.userProfiles")}</a>
            @if(frame.signedIn())
            <%-- Arbitrations (ADR-060): every signed-in user sees the arbitrations of which the user is a party or which
                 the user started; judges and admins see all of them. --%>
            <a class="nav-link fw-semibold py-2" href="${frame.url(Frame.ARBITRATIONS)}"><i class="bi bi-bank me-2" aria-hidden="true"></i>${t.text("nav.arbitrations")}</a>
            @endif
            @if(frame.admin())
                <%-- The admin menu (ADR-059, ADR-064), for the role ADMIN only. --%>
                <div class="dcis-admin-menu mt-3 pt-2 border-top border-light-subtle" role="group" aria-labelledby="dcis-admin-menu-title">
                    <h2 class="small text-uppercase fw-semibold mb-1 opacity-75" id="dcis-admin-menu-title">${t.text("nav.admin")}</h2>
                    <%-- The shared profile pages of torg-security (ADR-064) with the locked and the closed profiles. --%>
                    <a class="nav-link fw-semibold py-2" id="dcis-admin-user-profiles" href="${frame.url(Frame.ADMIN_USER_PROFILES)}"><i class="bi bi-people-fill me-2" aria-hidden="true"></i>${t.text("nav.admin.userProfiles")}</a>
                    <a class="nav-link fw-semibold py-2" href="${frame.url(Frame.SYSTEM_INFORMATION)}"><i class="bi bi-megaphone-fill me-2" aria-hidden="true"></i>${t.text("system-information.menu")}</a>
                    <a class="nav-link fw-semibold py-2" href="${frame.url(Frame.NEWS_CONSENT_EVIDENCE)}"><i class="bi bi-shield-lock me-2" aria-hidden="true"></i>${t.text("news-consent.evidence.heading")}</a>
                </div>
            @endif
        </nav>

        <div class="mt-auto pt-3 border-top border-light-subtle d-flex flex-column gap-3">
            <%-- The faction selection is public and needs no CSRF token, so anonymous viewing creates no session. It
                 stands above the user block (login, own profile, bell, logout). --%>
            <form method="post" action="${frame.factionUrl()}" class="d-flex flex-column gap-1">
                @if(frame.currentUrl() != null)
                    <input type="hidden" name="returnTo" value="${frame.currentUrl()}">
                @endif
                <label class="form-label small mb-0" for="dcis-faction">${t.text("nav.faction")}</label>
                <%-- The change of the faction needs the button: a select box that sends its form on change would
                     reload the page on the first arrow key (WCAG 3.2.2). The form works without JavaScript. --%>
                <div class="d-flex gap-2">
                    <select class="form-select form-select-sm dcis-faction-select" id="dcis-faction" name="faction">
                        @for(var option : frame.factions())
                            <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                        @endfor
                    </select>
                    <button type="submit" class="btn btn-sm btn-outline-light flex-shrink-0" id="dcis-faction-switch"><i class="bi bi-arrow-left-right me-1" aria-hidden="true"></i>${t.text("nav.switch")}</button>
                </div>
            </form>

            <div class="dcis-user-block d-flex flex-column gap-2">
                @if(frame.signedIn())
                    <%-- The own user profile and the bell, together as wide as Log out (ADR-024). --%>
                    @template.torg.messages.profileRow(name = frame.userName(), href = frame.url(Frame.OWN_USER_PROFILE),
                        id = "dcis-own-profile", text = de.paladinsinn.torg.core.content.message.MessageTexts.forLocale(t.locale()))
                    <form method="post" action="${frame.ctx()}/logout">
                        @if(frame.csrf() != null)
                            <input type="hidden" name="${frame.csrf().parameterName()}" value="${frame.csrf().token()}">
                        @endif
                        <button type="submit" class="btn btn-sm btn-outline-light w-100">
                            <i class="bi bi-box-arrow-right me-1" aria-hidden="true"></i>${t.text("nav.logout")}
                        </button>
                    </form>
                @else
                    <a class="btn btn-sm btn-danger w-100" href="${frame.loginReturnUrl()}">
                        <i class="bi bi-key-fill me-1" aria-hidden="true"></i>${t.text("nav.login")}
                    </a>
                @endif
            </div>

            <%-- The language bar (ADR-044): plain links, so it works without JavaScript; the flags of torg-content
                 (ADR-054) carry the name of the language in the language itself as text alternative. --%>
            <nav class="dcis-language-bar" aria-label="${t.text("nav.language")}">
                <ul class="list-unstyled d-flex flex-wrap gap-2 mb-0">
                    @for(var language : frame.languageLinks())
                        <li>
                            <a class="dcis-language-flag${language.current() ? " active" : ""}" href="${language.href()}"
                               lang="${language.tag()}" hreflang="${language.tag()}" title="${language.label()}"
                               aria-current="${language.current() ? "true" : null}">
                                @if(language.flagUrl() != null)
                                    <img src="${language.flagUrl()}" alt="${language.label()}" width="32" height="24" class="d-block rounded-1">
                                @else
                                    ${language.label()}
                                @endif
                            </a>
                        </li>
                    @endfor
                </ul>
            </nav>
        </div>
    </div>
</aside>
