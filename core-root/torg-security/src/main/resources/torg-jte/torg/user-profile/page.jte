<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The content of a full profile page (ADR-064), shared by the Torg systems. The layout template of the application
     (torg.security.web.layout-view) calls it inside its own layout:

         @param de.paladinsinn.torg.core.security.web.UserProfilePage page
         @template.app.layout(title = page.title(), content = @`@template.torg.user-profile.page(page = page)`)

     page   the page: its kind, its view model, and the texts. --%>
@import de.paladinsinn.torg.core.security.web.UserProfilePage.Kind
@param de.paladinsinn.torg.core.security.web.UserProfilePage page

<div class="torg-user-profile">
@if(page.kind() == Kind.LIST)
    @template.torg.user-profile.list(view = page.list(), t = page.t())
@elseif(page.kind() == Kind.DETAIL)
    @template.torg.user-profile.detail(view = page.detail(), t = page.t(), fieldErrors = page.fieldErrors())
@elseif(page.kind() == Kind.FORM)
    @template.torg.user-profile.form(view = page.form(), t = page.t(), fieldErrors = page.fieldErrors())
@elseif(page.kind() == Kind.API_KEY_FORM)
    @template.torg.user-profile.apiKeyForm(view = page.apiKeyForm(), t = page.t(), fieldErrors = page.fieldErrors())
@elseif(page.kind() == Kind.API_KEY_CREATED)
    @template.torg.user-profile.apiKeyCreated(view = page.apiKeyCreated(), t = page.t())
@else
    @template.torg.user-profile.error(view = page.error(), t = page.t())
@endif
</div>
