<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A tab of the DCIS on the shared profile page of torg-security (ProfileExtension, ADR-064): it loads the operatives
     of the profile in the faction of the session from the DCIS at once and puts them in its place. The tab is
     public.

     context   the profile and the viewer. --%>
@param de.paladinsinn.torg.core.security.web.UserProfileViewModels.FragmentContext context

<div id="dcis-profile-operatives-loader" hx-get="${context.profileUrl()}/operatives"
     hx-trigger="load" hx-swap="outerHTML" aria-busy="true">
    <div class="spinner-border spinner-border-sm text-secondary" aria-hidden="true"></div>
</div>
