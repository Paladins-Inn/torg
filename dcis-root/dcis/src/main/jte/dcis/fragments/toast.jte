<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- A notification as the shared toast of torg-content (ADR-024, ADR-043). Its text comes from the bundles by the fixed
     code, never from the request.
     visible: the toast of a redirect, rendered visible so that it shows without JavaScript as well, and marked with its
     code; otherwise the content of a template that dcis.js clones for an HTMX request (dcis.notice). --%>
@import de.paladinsinn.torg.dcis.web.model.Notice
@param de.paladinsinn.torg.core.i18n.MessageLocalizer t
@param Notice notice
@param boolean visible
@param String loginUrl = null

@template.torg.messages.toast(toast = notice.toast(t, visible, loginUrl), text = de.paladinsinn.torg.core.content.message.MessageTexts.forLocale(t.locale()))
