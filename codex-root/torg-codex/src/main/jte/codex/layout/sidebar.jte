<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.codex.domain.catalog.NavigationSection
@param de.paladinsinn.torg.codex.web.codex.model.NavContextViewModel nav
@param de.paladinsinn.torg.codex.web.notification.SyncIndicator syncIndicator = de.paladinsinn.torg.codex.web.notification.SyncIndicator.NONE
!{var menu = de.paladinsinn.torg.codex.api.security.CodexAdministration.menu();}

<aside class="codex-sidebar offcanvas-lg offcanvas-start d-flex flex-column" tabindex="-1"
       id="codexSidebar" aria-labelledby="codexSidebarLabel">
    <div class="offcanvas-header d-lg-none">
        <h2 class="offcanvas-title h6 mb-0" id="codexSidebarLabel">Navigation</h2>
        <button type="button" class="btn-close btn-close-white" data-bs-dismiss="offcanvas"
                data-bs-target="#codexSidebar" aria-label="Close"></button>
    </div>
    <div class="offcanvas-body d-flex flex-column flex-grow-1 p-3">
        <a class="codex-sidebar-brand d-none d-lg-block mb-3" href="/">
            <img src="/themes/codex/img/torg_logo.webp" alt="Torg Codex" width="1080" height="305">
        </a>

        <nav aria-label="Main navigation" class="flex-grow-1 overflow-y-auto">
            @for(var group : nav.sections())
                !{var sectionId = "nav-section-" + group.section().getSlug();}
                <div class="mb-2">
                    <button class="codex-sidebar-section-toggle btn d-flex align-items-center justify-content-between py-2 fw-semibold"
                            type="button" data-bs-toggle="collapse" data-bs-target="#${sectionId}"
                            aria-expanded="${nav.isSectionActive(group.section())}" aria-controls="${sectionId}">
                        <span><i class="bi ${group.section().getIcon()} me-2" aria-hidden="true"></i>${group.section().getDisplayName()}</span>
                        <i class="bi bi-chevron-down small" aria-hidden="true"></i>
                    </button>
                    <div class="collapse${nav.isSectionActive(group.section()) ? " show" : ""}" id="${sectionId}">
                        <ul class="nav flex-column ms-3">
                            @for(var area : group.areas())
                                <li class="nav-item">
                                    <a class="nav-link py-1${nav.activeArea() == area ? " active" : ""}"
                                       href="${area.canonicalPath()}">
                                        <i class="bi ${area.icon()} me-2" aria-hidden="true"></i>${area.displayName()}
                                    </a>
                                </li>
                            @endfor
                            @if(group.section() == NavigationSection.REFERENCE)
                                <li class="nav-item">
                                    <a class="nav-link py-1" href="/articles/credits">
                                        <i class="bi bi-award me-2" aria-hidden="true"></i>Credits
                                    </a>
                                </li>
                            @endif
                        </ul>
                    </div>
                </div>
            @endfor
            @if(menu.administration())
                <%-- The menu group Administration (ADR-064), like the DCIS: only the entries of the roles of the caller. --%>
                <div class="codex-admin-menu mt-3 pt-2 border-top border-light-subtle" role="group" aria-labelledby="codex-admin-menu-title">
                    <h2 class="small text-uppercase fw-semibold mb-1 opacity-75" id="codex-admin-menu-title">Administration</h2>
                    <ul class="nav flex-column ms-3">
                        @if(menu.profiles() != null)
                            <li class="nav-item">
                                <a class="nav-link py-1" id="codex-admin-user-profiles" href="${menu.profiles()}"><i class="bi bi-person-vcard me-2" aria-hidden="true"></i>User profiles</a>
                            </li>
                        @endif
                        @if(menu.systemInformation() != null)
                            <li class="nav-item">
                                <a class="nav-link py-1" id="codex-admin-system-information" href="${menu.systemInformation()}"><i class="bi bi-megaphone me-2" aria-hidden="true"></i>System information</a>
                            </li>
                        @endif
                        @if(menu.editorial() != null)
                            <li class="nav-item">
                                <a class="nav-link py-1" id="codex-admin-editorial" href="${menu.editorial()}"><i class="bi bi-pencil-square me-2" aria-hidden="true"></i>Editorial pages</a>
                            </li>
                        @endif
                    </ul>
                </div>
            @endif
        </nav>

        <div class="mt-auto pt-3 border-top border-light-subtle d-flex flex-column gap-2">
            <div>
                <span class="badge rounded-pill text-bg-secondary">
                    <i class="bi ${nav.signedIn() ? "bi-unlock-fill" : "bi-book"} me-1" aria-hidden="true"></i>${nav.authStatusTag()}
                </span>
            </div>
            @if(nav.signedIn())
                <%-- A DriveThruRPG library: the sign-in with the key, or OpenID Connect with the key of the profile (ADR-064). --%>
                <div data-sync-status aria-live="polite">@template.codex.fragments.syncStatus(indicator = syncIndicator)</div>
                <form method="post"
                      action="/library/reload"
                      hx-post="/library/reload"
                      hx-target="#codex-toast-container"
                      hx-swap="beforeend">
                    @if(nav.csrf() != null)
                        <input type="hidden" name="${nav.csrf().parameterName()}" value="${nav.csrf().token()}">
                    @endif
                    <button type="submit" class="btn btn-sm btn-outline-warning w-100">
                        <i class="bi bi-arrow-clockwise me-1" aria-hidden="true"></i>Reload Library
                    </button>
                </form>
            @endif
            @if(nav.signedIn() || menu.userName() != null)
                <%-- The own profile of an OpenID Connect sign-in (ADR-064) and the bell, as wide as Sign Out (ADR-024). A
                     visitor signed in only with the DriveThruRPG key has no profile: the bell fills the row. --%>
                @template.torg.messages.profileRow(name = menu.ownProfile() != null ? menu.userName() : null, href = menu.ownProfile(),
                    id = "codex-own-profile", text = de.paladinsinn.torg.core.content.message.MessageTexts.forLocale(java.util.Locale.UK))
                <%-- One Sign Out ends the whole session: the DriveThruRPG library and the OpenID Connect sign-in. --%>
                <a class="btn btn-sm btn-outline-light w-100" href="/logout">
                    <i class="bi bi-box-arrow-right me-1" aria-hidden="true"></i>Sign Out
                </a>
            @else
                <a class="btn btn-sm btn-warning w-100" href="/login">
                    <i class="bi bi-key-fill me-1" aria-hidden="true"></i>Sign In
                </a>
                @if(menu.ssoSignIn() != null)
                    <a class="btn btn-sm btn-outline-light w-100" id="codex-sso-sign-in" href="${menu.ssoSignIn()}">
                        <i class="bi bi-person-badge me-1" aria-hidden="true"></i>Sign in with your account
                    </a>
                @endif
            @endif
        </div>
    </div>
</aside>
