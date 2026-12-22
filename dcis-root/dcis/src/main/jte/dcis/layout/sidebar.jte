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
        @template.dcis.fragments.brand(brand = frame.brand(), cssClass = "dcis-brand d-none d-lg-flex mb-3", url = frame.listUrl())

        <nav aria-label="${t.text("nav.main")}" class="flex-grow-1 overflow-y-auto">
            <div class="fw-semibold py-2"><i class="bi bi-person me-2"></i>${t.text("nav.operators")}</div>
            <ul class="nav flex-column ms-3">
                <li class="nav-item">
                    <a class="nav-link py-1" href="${frame.listUrl()}"><i class="bi bi-list me-2"></i>${t.text("nav.operators.list")}</a>
                </li>
                @if(frame.signedIn())
                    <li class="nav-item">
                        <a class="nav-link py-1" href="${frame.newUrl()}"><i class="bi bi-plus-lg me-2"></i>${t.text("nav.operators.new")}</a>
                    </li>
                @endif
            </ul>
            <div class="fw-semibold py-2"><i class="bi bi-map me-2" aria-hidden="true"></i>${t.text("nav.missions")}</div>
            <ul class="nav flex-column ms-3">
                <li class="nav-item">
                    <a class="nav-link py-1" href="${frame.url(Frame.MISSIONS)}"><i class="bi bi-list me-2" aria-hidden="true"></i>${t.text("nav.missions.list")}</a>
                </li>
            </ul>
            @if(frame.signedIn())
                <div class="fw-semibold py-2"><i class="bi bi-megaphone me-2" aria-hidden="true"></i>${t.text("nav.briefings")}</div>
                <ul class="nav flex-column ms-3">
                    <li class="nav-item">
                        <a class="nav-link py-1" href="${frame.url(Frame.BRIEFINGS)}"><i class="bi bi-list me-2" aria-hidden="true"></i>${t.text("nav.briefings.list")}</a>
                    </li>
                    <li class="nav-item">
                        <a class="nav-link py-1" href="${frame.url(Frame.BRIEFINGS + "/calendar")}"><i class="bi bi-calendar3 me-2" aria-hidden="true"></i>${t.text("nav.briefings.calendar")}</a>
                    </li>
                </ul>
                <div class="fw-semibold py-2"><i class="bi bi-journal-check me-2" aria-hidden="true"></i>${t.text("nav.debriefs")}</div>
                <ul class="nav flex-column ms-3">
                    <li class="nav-item">
                        <a class="nav-link py-1" href="${frame.url(Frame.DEBRIEFS)}"><i class="bi bi-list me-2" aria-hidden="true"></i>${t.text("nav.debriefs.list")}</a>
                    </li>
                </ul>
                <div class="fw-semibold py-2"><i class="bi bi-file-earmark-text me-2" aria-hidden="true"></i>${t.text("nav.reports")}</div>
                <ul class="nav flex-column ms-3">
                    <li class="nav-item">
                        <a class="nav-link py-1" href="${frame.url(Frame.REPORTS)}"><i class="bi bi-list me-2" aria-hidden="true"></i>${t.text("nav.reports.list")}</a>
                    </li>
                </ul>
                <div class="fw-semibold py-2"><i class="bi bi-chat-left-text me-2" aria-hidden="true"></i>${t.text("nav.notes")}</div>
                <ul class="nav flex-column ms-3">
                    <li class="nav-item">
                        <a class="nav-link py-1" href="${frame.url(Frame.NOTES_TO_OPERATIVES)}"><i class="bi bi-list me-2" aria-hidden="true"></i>${t.text("nav.notes.list")}</a>
                    </li>
                </ul>
                <div class="fw-semibold py-2"><i class="bi bi-person-gear me-2" aria-hidden="true"></i>${t.text("nav.commanders")}</div>
                <ul class="nav flex-column ms-3">
                    <li class="nav-item">
                        <a class="nav-link py-1" href="${frame.url(Frame.COMMANDER)}"><i class="bi bi-person-circle me-2" aria-hidden="true"></i>${t.text("nav.commanders.own")}</a>
                    </li>
                </ul>
            @endif
            <div class="fw-semibold py-2"><i class="bi bi-flag me-2" aria-hidden="true"></i>${t.text("nav.factions")}</div>
            <ul class="nav flex-column ms-3">
                <li class="nav-item">
                    <a class="nav-link py-1" href="${frame.factionListUrl()}"><i class="bi bi-list me-2"></i>${t.text("nav.factions.list")}</a>
                </li>
                @if(frame.privileged())
                    <li class="nav-item">
                        <a class="nav-link py-1" href="${frame.newFactionUrl()}"><i class="bi bi-plus-lg me-2"></i>${t.text("nav.factions.new")}</a>
                    </li>
                @endif
            </ul>
            <%-- User profiles (ADR-056): the list is public, the own profile needs a login. --%>
            <div class="fw-semibold py-2"><i class="bi bi-person-vcard me-2" aria-hidden="true"></i>${t.text("nav.userProfiles")}</div>
            <ul class="nav flex-column ms-3">
                <li class="nav-item">
                    <a class="nav-link py-1" href="${frame.ctx()}/user-profile"><i class="bi bi-list me-2" aria-hidden="true"></i>${t.text("nav.userProfiles.list")}</a>
                </li>
                @if(frame.signedIn())
                    <li class="nav-item">
                        <a class="nav-link py-1" href="${frame.ctx()}/user-profile/me"><i class="bi bi-person-circle me-2" aria-hidden="true"></i>${t.text("nav.userProfiles.me")}</a>
                    </li>
                @endif
            </ul>
        </nav>

        <div class="mt-auto pt-3 border-top border-light-subtle d-flex flex-column gap-3">
            @if(frame.signedIn())
                <div class="small"><i class="bi bi-person-circle me-1"></i>${t.text("nav.user", frame.userName())}</div>
                <form method="post" action="${frame.ctx()}/logout">
                    @if(frame.csrf() != null)
                        <input type="hidden" name="${frame.csrf().parameterName()}" value="${frame.csrf().token()}">
                    @endif
                    <button type="submit" class="btn btn-sm btn-outline-light w-100">
                        <i class="bi bi-box-arrow-right me-1"></i>${t.text("nav.logout")}
                    </button>
                </form>
            @else
                <a class="btn btn-sm btn-danger w-100" href="${frame.ctx()}/oauth2/authorization/sso">
                    <i class="bi bi-key-fill me-1"></i>${t.text("nav.login")}
                </a>
            @endif

            <%-- The faction selection is public and needs no CSRF token, so anonymous viewing creates no session. --%>
            <form method="post" action="${frame.factionUrl()}" class="d-flex flex-column gap-1">
                <label class="form-label small mb-0" for="dcis-faction">${t.text("nav.faction")}</label>
                <select class="form-select form-select-sm" id="dcis-faction" name="faction" data-autosubmit>
                    @for(var option : frame.factions())
                        <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                    @endfor
                </select>
                <noscript><button type="submit" class="btn btn-sm btn-outline-light">${t.text("nav.switch")}</button></noscript>
            </form>

            <form method="get" action="${frame.currentUrl()}" class="d-flex flex-column gap-1">
                @for(var kept : frame.keptParams())
                    <input type="hidden" name="${kept.value()}" value="${kept.label()}">
                @endfor
                <label class="form-label small mb-0" for="dcis-language">${t.text("nav.language")}</label>
                <select class="form-select form-select-sm" id="dcis-language" name="lang" data-autosubmit>
                    @for(var option : frame.languages())
                        <option value="${option.value()}" selected="${option.selected()}">${option.label()}</option>
                    @endfor
                </select>
                <noscript><button type="submit" class="btn btn-sm btn-outline-light">${t.text("nav.switch")}</button></noscript>
            </form>
        </div>
    </div>
</aside>
