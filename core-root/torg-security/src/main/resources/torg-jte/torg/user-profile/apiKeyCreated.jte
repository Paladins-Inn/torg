<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- Shows a new API key once (ADR-061, ADR-064): only its digest is stored, so nobody can show it again.
     The button copies the key with the shared script /torg/js/copy.js, which the layout of the application loads; without
     it, the button is hidden.

     view   the new key.
     t      the texts. --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyCreatedView view
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t

<h1 class="h4 mb-4"><i class="bi bi-key me-2" aria-hidden="true"></i>${t.text("user-profile.api-key.created.title")}</h1>

<div class="alert alert-warning" role="alert" id="torg-up-ak-once">
    <strong>${t.text("user-profile.api-key.created.once")}</strong>
</div>

<div class="mb-3">
    <label class="form-label" for="torg-up-ak-secret">${t.text("user-profile.api-key.created.secret")}</label>
    <div class="input-group">
        <input class="form-control font-monospace" id="torg-up-ak-secret" type="text" value="${view.secret()}" readonly
               autocomplete="off" spellcheck="false" aria-describedby="torg-up-ak-once torg-up-ak-usage">
        <button type="button" class="btn btn-outline-secondary" hidden data-torg-copy="#torg-up-ak-secret"
                data-torg-copy-status="#torg-up-ak-copy-status" data-torg-copy-done="${t.text("user-profile.api-key.created.copied")}"
                data-torg-copy-failed="${t.text("user-profile.api-key.created.copy-by-hand")}" aria-label="${t.text("user-profile.api-key.created.copy")}">
            <i class="bi bi-clipboard" aria-hidden="true"></i><span class="d-none d-sm-inline ms-1">${t.text("user-profile.api-key.created.copy")}</span></button>
    </div>
    <div class="form-text" id="torg-up-ak-copy-status" role="status"></div>
    <div class="form-text" id="torg-up-ak-usage">${t.text("user-profile.api-key.created.usage", view.header())}</div>
</div>

<dl class="row">
    <dt class="col-sm-3">${t.text("user-profile.api-key.prefix")}</dt><dd class="col-sm-9"><code>${view.prefix()}</code></dd>
    <dt class="col-sm-3">${t.text("user-profile.field.description")}</dt><dd class="col-sm-9">${view.description()}</dd>
    <dt class="col-sm-3">${t.text("user-profile.field.roles")}</dt><dd class="col-sm-9">${view.roles()}</dd>
    <dt class="col-sm-3">${t.text("user-profile.field.expires")}</dt><dd class="col-sm-9">${view.expires()}</dd>
</dl>

<a class="btn btn-primary" href="${view.backUrl()}"><i class="bi bi-arrow-left me-1" aria-hidden="true"></i>${t.text("user-profile.api-key.created.back")}</a>
