<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The layout of the shared profile pages of torg-security in the reader layout (ADR-064):
     torg.security.web.layout-view = codex/layout/userProfile. --%>
@param de.paladinsinn.torg.core.security.web.UserProfilePage page

@template.codex.layout.page(title = page.title(), nav = de.paladinsinn.torg.codex.web.profile.ProfileLayout.nav(), lang = page.t().locale().toLanguageTag(), content = @`@template.torg.user-profile.page(page = page)`)
