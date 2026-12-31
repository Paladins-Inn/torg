<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.dcis.web.model.BriefingHandlerBlocksView view

!{var t = view.frame().t();}
!{var csrf = view.frame().csrf();}
@template.dcis.layout.page(frame = view.frame(), failed = !view.errors().isEmpty(), title = t.text("briefing.blocked-handlers.heading"), content = @`
    <div class="dcis-page-header d-flex flex-wrap align-items-center gap-3 mb-4">
        <h1 class="h4 mb-0"><i class="bi bi-person-x me-2" aria-hidden="true"></i>${t.text("briefing.blocked-handlers.heading")}</h1>
    </div>

    @template.dcis.fragments.errors(errors = view.errors(), t = t)

    <p>${t.text("briefing.blocked-handlers.hint")}</p>

    <section class="mb-4" aria-labelledby="dcis-blocked-heading">
        <h2 class="h5" id="dcis-blocked-heading">${t.text("briefing.blocked-handlers.blocked")}</h2>
        @if(view.blocked().isEmpty())
            <p class="text-muted">${t.text("briefing.blocked-handlers.none")}</p>
        @else
            <ul class="list-group mb-3">
                @for(var handler : view.blocked())
                    <li class="list-group-item d-flex flex-wrap align-items-center justify-content-between gap-2">
                        <span>${handler.name()}@if(!handler.operatives().isEmpty()) <span class="text-muted">(${handler.operatives()})</span>@endif</span>
                        <form method="post" action="${view.url()}/unblock">
                            @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                            <input type="hidden" name="handler" value="${handler.id()}">
                            <button type="submit" class="btn btn-sm btn-outline-primary"
                                    aria-label="${t.text("briefing.blocked-handlers.unblock-named", handler.name())}"><i class="bi bi-unlock me-1" aria-hidden="true"></i>${t.text("briefing.blocked-handlers.unblock")}</button>
                        </form>
                    </li>
                @endfor
            </ul>
        @endif
    </section>

    <section class="mb-4" aria-labelledby="dcis-blockable-heading">
        <h2 class="h5" id="dcis-blockable-heading">${t.text("briefing.blocked-handlers.blockable")}</h2>
        @if(view.blockable().isEmpty())
            <p class="text-muted">${t.text("briefing.blocked-handlers.no-candidates")}</p>
        @else
            <ul class="list-group mb-3">
                @for(var handler : view.blockable())
                    <li class="list-group-item d-flex flex-wrap align-items-center justify-content-between gap-2">
                        <span>${handler.name()}@if(!handler.operatives().isEmpty()) <span class="text-muted">(${handler.operatives()})</span>@endif</span>
                        <form method="post" action="${view.url()}/block">
                            @if(csrf != null)<input type="hidden" name="${csrf.parameterName()}" value="${csrf.token()}">@endif
                            <input type="hidden" name="handler" value="${handler.id()}">
                            <button type="submit" class="btn btn-sm btn-outline-danger"
                                    aria-label="${t.text("briefing.blocked-handlers.block-named", handler.name())}"><i class="bi bi-person-x me-1" aria-hidden="true"></i>${t.text("briefing.blocked-handlers.block")}</button>
                        </form>
                    </li>
                @endfor
            </ul>
        @endif
    </section>

    <a class="btn btn-outline-secondary" href="${view.briefingUrl()}"><i class="bi bi-arrow-left me-1" aria-hidden="true"></i>${t.text("briefing.blocked-handlers.back")}</a>
`)
