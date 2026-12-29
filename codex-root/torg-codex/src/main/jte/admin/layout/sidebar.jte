<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param java.util.List<de.paladinsinn.torg.codex.web.admin.EditorialViews.Option> areas
@param String editor = null
!{var menu = de.paladinsinn.torg.codex.api.security.CodexAdministration.menu();}
!{var catalogEvents = de.paladinsinn.torg.codex.api.security.CodexAdministration.catalogEvents();}

<aside class="codex-sidebar offcanvas-lg offcanvas-start d-flex flex-column" tabindex="-1"
       id="adminSidebar" aria-labelledby="adminSidebarLabel">
    <div class="offcanvas-header d-lg-none">
        <h2 class="offcanvas-title h6 mb-0" id="adminSidebarLabel">Administration</h2>
        <button type="button" class="btn-close btn-close-white" data-bs-dismiss="offcanvas"
                data-bs-target="#adminSidebar" aria-label="Close"></button>
    </div>
    <div class="offcanvas-body d-flex flex-column flex-grow-1 p-3">
        <a class="codex-sidebar-brand d-none d-lg-block mb-1" href="/admin">
            <img src="/themes/codex/img/torg_logo.webp" alt="Torg Codex Administration" width="1080" height="305">
        </a>
        <p class="codex-admin-sidebar-tag d-none d-lg-block small text-uppercase mb-3">
            <i class="bi bi-sliders me-1" aria-hidden="true"></i>Administration
        </p>

        <nav aria-label="Administration navigation" class="flex-grow-1 overflow-y-auto">
            <h3 class="codex-admin-sidebar-heading h6 fw-semibold py-2 mb-0" id="admin-nav-catalog">
                <i class="bi bi-pencil-square me-2" aria-hidden="true"></i>Catalog
            </h3>
            <ul class="nav flex-column ms-3" id="editorial-areas" aria-labelledby="admin-nav-catalog">
                @for(var area : areas)
                    <li class="nav-item">
                        <a class="nav-link py-1${area.checked() ? " active" : ""}" href="${area.value()}"
                           aria-current="${area.checked() ? "page" : null}">${area.label()}</a>
                    </li>
                @endfor
            </ul>
            @if(menu.profiles() != null || menu.systemInformation() != null || catalogEvents != null)
                <h3 class="codex-admin-sidebar-heading h6 fw-semibold py-2 mb-0" id="admin-nav-site">
                    <i class="bi bi-megaphone me-2" aria-hidden="true"></i>Site
                </h3>
                <ul class="nav flex-column ms-3" id="admin-site" aria-labelledby="admin-nav-site">
                    @if(menu.profiles() != null)
                        <li class="nav-item">
                            <a class="nav-link py-1" id="admin-user-profiles" href="${menu.profiles()}">User profiles</a>
                        </li>
                    @endif
                    @if(menu.systemInformation() != null)
                        <li class="nav-item">
                            <a class="nav-link py-1" id="admin-system-information" href="${menu.systemInformation()}">System information</a>
                        </li>
                    @endif
                    @if(catalogEvents != null)
                        <li class="nav-item">
                            <a class="nav-link py-1" id="admin-catalog-events" href="${catalogEvents}">Factions and cosms for other systems</a>
                        </li>
                    @endif
                </ul>
            @endif
        </nav>

        <div class="mt-auto pt-3 border-top border-light-subtle d-flex flex-column gap-2">
            <%-- The own profile and the bell, together as wide as the other buttons (ADR-024). --%>
            @template.torg.messages.profileRow(name = editor, href = menu.ownProfile(), id = "admin-editor",
                text = de.paladinsinn.torg.core.content.message.MessageTexts.forLocale(java.util.Locale.UK))
            <a class="btn btn-sm btn-warning w-100" href="/">
                <i class="bi bi-book me-1" aria-hidden="true"></i>Open the codex
            </a>
        </div>
    </div>
</aside>
