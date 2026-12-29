<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.AuthPageViewModel model

@template.codex.layout.page(title = "Sign Out", nav = model.nav(), csrf = model.csrf(), content = @`
    <div class="row justify-content-center my-5">
        <div class="col-12 col-md-8 col-lg-5">
            <div class="card border-0 shadow-sm">
                <div class="card-header codex-banner py-3">
                    <h1 class="h5 mb-0">
                        <i class="bi bi-box-arrow-right me-2 text-warning" aria-hidden="true"></i>Sign Out of Torg Codex
                    </h1>
                </div>
                <div class="card-body p-4">
                    <%-- The controller sets the CSRF token only for a signed-in session, with the DriveThruRPG key, with OpenID Connect, or both. --%>
                    @if(model.csrf() != null)
                        <p class="text-muted mb-4">
                            Signing out ends every sign-in of this browser session, with the DriveThruRPG key and with your account, and returns the codex to free-tier Core Rulebook access.
                        </p>
                        <form action="/logout" method="post" class="d-grid gap-2">
                            @if(model.csrf() != null)
                                <input type="hidden" name="${model.csrf().parameterName()}" value="${model.csrf().token()}">
                            @endif
                            <button type="submit" class="btn btn-danger">
                                <i class="bi bi-box-arrow-right me-1" aria-hidden="true"></i>Sign Out
                            </button>
                            <a href="/" class="btn btn-outline-secondary"><i class="bi bi-x-lg me-1" aria-hidden="true"></i>Cancel and Return to Codex</a>
                        </form>
                    @else
                        <p class="text-muted mb-4">
                            You are currently not signed in and are already browsing free-tier Core Rulebook content.
                        </p>
                        <div class="d-grid gap-2">
                            <a href="/login" class="btn btn-warning">
                                <i class="bi bi-key-fill me-1" aria-hidden="true"></i>Sign In
                            </a>
                            <a href="/" class="btn btn-outline-secondary"><i class="bi bi-arrow-left me-1" aria-hidden="true"></i>Return to Codex Home</a>
                        </div>
                    @endif
                </div>
            </div>
        </div>
    </div>
`)
