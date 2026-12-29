<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
!{var status = de.paladinsinn.torg.codex.status.CodexStatus.url();}
<footer class="codex-site-footer border-top py-3 mt-5 text-muted small">
    <div class="container d-flex flex-wrap justify-content-between align-items-center gap-2">
        <div>
            <a class="link-secondary text-decoration-none" href="/articles/imprint">
                <i class="bi bi-info-circle me-1" aria-hidden="true"></i>Imprint
            </a>
            <a class="link-secondary text-decoration-none" href="/articles/terms-of-service">
                <i class="bi bi-file-earmark-text me-1" aria-hidden="true"></i>Terms and Conditions
            </a>
            <a class="link-secondary text-decoration-none" href="/articles/data-protection">
                <i class="bi bi-shield-lock me-1" aria-hidden="true"></i>Data Protection
            </a>
            <a class="link-secondary text-decoration-none" href="${de.paladinsinn.torg.core.i18n.consent.CookieConsentView.settingsUrl()}">
                <i class="bi bi-cookie me-1" aria-hidden="true"></i>Cookie Settings
            </a>
            <a class="link-secondary text-decoration-none" href="/articles/about">
                <i class="bi bi-people me-1" aria-hidden="true"></i>About the Torg Codex
            </a>
            <a class="link-secondary text-decoration-none" href="/articles/changelog">
                <i class="bi bi-clock-history me-1" aria-hidden="true"></i>Changelog
            </a>
            @if(status != null)
            <a class="link-secondary text-decoration-none" href="${status}" target="_blank" rel="noopener noreferrer">
                <i class="bi bi-patch-check me-1" aria-hidden="true"></i>System Status<span class="visually-hidden"> (opens in a new tab)</span>
            </a>
            @endif
        </div>
        <div>
            With permission of Ulisses Spiele. <em>Torg</em> and <em>Torg: Eternity</em> are trademarks of Ulisses Medien und Spiele Distributions GmbH.
        </div>
    </div>
</footer>
