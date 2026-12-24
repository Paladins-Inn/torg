<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The API keys tab of a user profile (ADR-061): the keys without their secrets, with roles, expiry, and rate limit,
     the link to a new key (owner only), the change of a key (owner and admins), and the revocation with confirmation
     (owner, judges, and admins). HTMX loads this fragment into the tab. --%>
@param de.paladinsinn.torg.dcis.web.model.ApiKeysView view

!{var t = view.t();}
<div id="dcis-api-keys">
    <p class="text-muted" id="dcis-api-keys-hint">${t.text("apiKeys.hint")}</p>
    @if(view.newUrl() != null)
        <p><a class="btn btn-primary" href="${view.newUrl()}"><i class="bi bi-key me-1" aria-hidden="true"></i>${t.text("apiKeys.action.new")}</a></p>
    @endif
    @if(view.rows().isEmpty())
        <p class="text-muted">${t.text("apiKeys.empty")}</p>
    @else
        <div class="table-responsive">
            <table class="table table-sm align-middle" aria-describedby="dcis-api-keys-hint">
                <caption class="visually-hidden">${t.text("apiKeys.caption")}</caption>
                <thead>
                <tr>
                    <th scope="col">${t.text("apiKeys.prefix")}</th>
                    <th scope="col">${t.text("apiKeys.description")}</th>
                    <th scope="col">${t.text("apiKeys.roles")}</th>
                    <th scope="col">${t.text("apiKeys.created")}</th>
                    <th scope="col">${t.text("apiKeys.expires")}</th>
                    <th scope="col">${t.text("apiKeys.lastUsed")}</th>
                    <th scope="col">${t.text("apiKeys.rateLimit")}</th>
                    <th scope="col"><span class="visually-hidden">${t.text("apiKeys.actions")}</span></th>
                </tr>
                </thead>
                <tbody>
                @for(var row : view.rows())
                    <tr>
                        <td><code>${row.prefix()}</code></td>
                        <td>${row.description()}</td>
                        <td>${row.roles()}</td>
                        <td>${row.created()}</td>
                        <td>
                            ${row.expires()}
                            @if(row.expired())
                                <span class="badge text-bg-warning ms-1">${t.text("apiKeys.expired")}</span>
                            @endif
                        </td>
                        <td>${row.lastUsed().isEmpty() ? t.text("apiKeys.lastUsed.never") : row.lastUsed()}</td>
                        <td>${row.rateLimit()}</td>
                        <td class="text-end text-nowrap">
                            @if(row.editUrl() != null)
                                <a class="btn btn-sm btn-outline-secondary me-1" href="${row.editUrl()}"
                                   aria-label="${t.text("apiKeys.action.edit.label", row.prefix())}"><i class="bi bi-pencil me-1" aria-hidden="true"></i>${t.text("apiKeys.action.edit")}</a>
                            @endif
                            <button type="button" class="btn btn-sm btn-outline-danger" data-bs-toggle="modal" data-bs-target="#${row.modalId()}"
                                    aria-label="${t.text("apiKeys.action.revoke.label", row.prefix())}">
                                <i class="bi bi-trash me-1" aria-hidden="true"></i>${t.text("apiKeys.action.revoke")}
                            </button>
                        </td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </div>
        @for(var row : view.rows())
            @template.dcis.fragments.confirmModal(modalId = row.modalId(), action = row.revokeUrl(), csrf = view.csrf(),
                title = t.text("apiKeys.confirm.revoke.title", row.prefix()), text = t.text("apiKeys.confirm.revoke.text"),
                confirm = t.text("apiKeys.action.revoke"), cancel = t.text("action.cancel"), danger = true)
        @endfor
    @endif
</div>
