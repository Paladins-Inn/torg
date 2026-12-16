<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@param de.paladinsinn.torg.codex.web.codex.model.SanitizedHtml content

@if(content != null && !content.isEmpty())
    <div class="codex-prose">$unsafe{content.html()}</div>
@endif
