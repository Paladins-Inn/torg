<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The API keys tab of a user profile (ADR-061, ADR-064), loaded by HTMX: the keys without their secrets, the link to
     a new key (owner only), the change of a key, and the revocation with a confirmation dialog.

     view   the keys.
     t      the texts. --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeysView view
@param de.paladinsinn.torg.core.security.web.UserProfileTexts t

<div id="torg-up-api-keys">
    <p class="text-body-secondary" id="torg-up-api-keys-hint">${t.text("user-profile.api-key.hint")}</p>
    @if(view.newUrl() != null)
        <p><a class="btn btn-primary" href="${view.newUrl()}"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>${t.text("user-profile.api-key.new")}</a></p>
    @endif
    @if(view.rows().isEmpty())
        <p class="text-body-secondary">${t.text("user-profile.api-key.empty")}</p>
    @else
        <div class="table-responsive">
            <table class="table table-sm align-middle" aria-describedby="torg-up-api-keys-hint">
                <caption class="visually-hidden">${t.text("user-profile.tab.api-keys")}</caption>
                <thead>
                <tr>
                    <th scope="col">${t.text("user-profile.api-key.prefix")}</th>
                    <th scope="col">${t.text("user-profile.field.description")}</th>
                    <th scope="col">${t.text("user-profile.field.roles")}</th>
                    <th scope="col">${t.text("user-profile.field.created")}</th>
                    <th scope="col">${t.text("user-profile.field.expires")}</th>
                    <th scope="col">${t.text("user-profile.api-key.last-used")}</th>
                    <th scope="col">${t.text("user-profile.field.rateLimit")}</th>
                    <th scope="col"><span class="visually-hidden">${t.text("user-profile.api-key.actions")}</span></th>
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr>
                        <td><code>${row.prefix()}</code></td>
                        <td>${row.description()}</td>
                        <td>${row.roles()}</td>
                        <td>${row.created()}</td>
                        <td>${row.expires()}
                            @if(row.expired())
                                <span class="badge text-bg-warning ms-1">${t.text("user-profile.api-key.expired")}</span>
                            @endif
                        </td>
                        <td>${row.lastUsed().isEmpty() ? t.text("user-profile.api-key.never") : row.lastUsed()}</td>
                        <td>${row.rateLimit()}</td>
                        <td class="text-end text-nowrap">
                            @if(row.editUrl() != null)
                                <a class="btn btn-sm btn-outline-secondary me-1" href="${row.editUrl()}"
                                   aria-label="${t.text("user-profile.api-key.edit.label", row.prefix())}"><i class="bi bi-pencil" aria-hidden="true"></i></a>
                            @endif
                            <button type="button" class="btn btn-sm btn-outline-danger" data-bs-toggle="modal" data-bs-target="#${row.modalId()}"
                                    aria-label="${t.text("user-profile.api-key.revoke.label", row.prefix())}"><i class="bi bi-trash" aria-hidden="true"></i></button>
                        </td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
        @for(var row : view.rows())
            @template.torg.user-profile.confirmModal(modalId = row.modalId(), action = row.revokeUrl(), csrf = view.csrf(),
                title = t.text("user-profile.api-key.revoke.title", row.prefix()), text = t.text("user-profile.api-key.revoke.text"),
                confirm = t.text("user-profile.api-key.revoke"), icon = "bi-trash", t = t)
        @endfor
    @endif
</div>
