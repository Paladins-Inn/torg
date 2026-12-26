<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The layout of the shared profile pages of torg-security in the page frame and the sidebar of the DCIS (ADR-064):
     torg.security.web.layout-view = dcis/layout/userProfile. --%>
@param de.paladinsinn.torg.core.security.web.UserProfilePage page

@template.dcis.layout.page(frame = de.paladinsinn.torg.dcis.web.ProfileLayout.frame(), title = page.title(), content = @`@template.torg.user-profile.page(page = page)`)
