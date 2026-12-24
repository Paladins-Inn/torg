<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- Shows a new API key once (ADR-061): the DCIS stores only its hash, so nobody can show it again. --%>
@param de.paladinsinn.torg.dcis.web.model.ApiKeyCreatedView view

!{var t = view.frame().t();}
@template.dcis.layout.page(frame = view.frame(), title = t.text("apiKeys.created.heading"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-key me-2" aria-hidden="true"></i>${t.text("apiKeys.created.heading")}</h1>
    </div>

    <div class="alert alert-warning" role="alert" id="ak-once">
        <strong>${t.text("apiKeys.created.once")}</strong>
    </div>

    <div class="mb-3">
        <label class="form-label" for="ak-secret">${t.text("apiKeys.created.secret")}</label>
        <input class="form-control font-monospace" id="ak-secret" type="text" value="${view.secret()}" readonly
               autocomplete="off" spellcheck="false" aria-describedby="ak-once ak-usage">
        <div class="form-text" id="ak-usage">${t.text("apiKeys.created.usage", view.header())}</div>
    </div>

    <dl class="row dcis-facts">
        <dt class="col-sm-3">${t.text("apiKeys.prefix")}</dt><dd class="col-sm-9"><code>${view.prefix()}</code></dd>
        <dt class="col-sm-3">${t.text("apiKeys.description")}</dt><dd class="col-sm-9">${view.description()}</dd>
        <dt class="col-sm-3">${t.text("apiKeys.roles")}</dt><dd class="col-sm-9">${view.roles()}</dd>
        <dt class="col-sm-3">${t.text("apiKeys.expires")}</dt><dd class="col-sm-9">${view.expires()}</dd>
    </dl>

    <a class="btn btn-primary" href="${view.backUrl()}"><i class="bi bi-arrow-left me-1" aria-hidden="true"></i>${t.text("apiKeys.created.back")}</a>
`)
