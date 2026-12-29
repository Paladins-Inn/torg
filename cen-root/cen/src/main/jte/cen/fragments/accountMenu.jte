<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The entries of the banner for a signed-in user (ADR-065): the links to the pages of the own roles, the own profile
     with its name (ADR-064) and the bell with the messages of the tab directly beside it (ADR-024), and the sign-out, a form with CSRF token. --%>
@param de.paladinsinn.torg.cen.web.AccountMenu account
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t

@for(var link : account.links())
    <a class="cen-banner-link" href="${link.href()}">${link.label()}</a>
@endfor
@if(account.profile() != null)
    @template.torg.messages.profileRow(text = de.paladinsinn.torg.core.content.message.MessageTexts.forLocale(t.locale()),
        name = account.profile().label(), href = account.profile().href(), id = "cen-own-profile", inSidebar = false)
@endif
<form method="post" action="${account.logoutUrl()}">
    <input type="hidden" name="${account.csrfName()}" value="${account.csrfToken()}">
    <button type="submit" class="cen-banner-link"><i class="bi bi-box-arrow-right me-1" aria-hidden="true"></i>${t.text("editor.nav.sign-out")}</button>
</form>
