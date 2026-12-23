<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.Frame frame

!{var t = frame.t();}
<footer class="dcis-site-footer border-top py-3 mt-5 text-muted small">
    <div class="container d-flex flex-wrap justify-content-between align-items-center gap-2">
        <div>
            <a class="me-3 text-reset text-nowrap" href="${frame.ctx()}/articles/imprint"><i class="bi bi-file-earmark-text me-1" aria-hidden="true"></i>${t.text("footer.impressum")}</a>
            <a class="me-3 text-reset text-nowrap" href="${frame.ctx()}/articles/changelog"><i class="bi bi-clock-history me-1" aria-hidden="true"></i>${t.text("footer.changelog")}</a>
            <a class="me-3 text-reset text-nowrap" href="${frame.ctx()}/articles/data-protection"><i class="bi bi-shield-lock me-1" aria-hidden="true"></i>${t.text("footer.privacy")}</a>
            <a class="me-3 text-reset text-nowrap" href="${frame.ctx()}/articles/terms-of-service"><i class="bi bi-file-earmark-text me-1" aria-hidden="true"></i>${t.text("footer.terms")}</a>
            <a class="text-reset text-nowrap" href="https://grafana.pandur.org/public-dashboards/7ba6624e6e04459b89d162182255b776" target="_blank" rel="noopener noreferrer"><i class="bi bi-patch-check me-1" aria-hidden="true"></i>${t.text("footer.status")}</a>
        </div>
        <div>${t.text("footer.trademark")}</div>
    </div>
</footer>
