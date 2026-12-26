<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The default layout of the profile pages (ADR-064): a bare HTML page without styles and scripts. An application
     replaces it with its own layout template (torg.security.web.layout-view). --%>
@param de.paladinsinn.torg.core.security.web.UserProfilePage page

<!DOCTYPE html>
<html lang="${page.t().locale().toLanguageTag()}">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${page.title()}</title>
</head>
<body>
<main class="container py-4">
    @template.torg.user-profile.page(page = page)
</main>
</body>
</html>
