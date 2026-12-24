<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.core.i18n.MessageLocalizer
@import de.paladinsinn.torg.dcis.notifications.ArbitrationTemplates.JudgeAssigned
@param JudgeAssigned model
@param MessageLocalizer t
# ${t.localize("notification.arbitration.judge-assigned.subject", model.name())}

${t.localize(model.automatic() ? "notification.arbitration.judge-assigned.body.automatic" : "notification.arbitration.judge-assigned.body.admin", model.name())}

@if(model.link() != null)
[${t.localize("notification.arbitration.link")}](${model.link().url()})
@endif
