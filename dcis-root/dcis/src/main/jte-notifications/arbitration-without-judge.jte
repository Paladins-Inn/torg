<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.core.i18n.MessageLocalizer
@import de.paladinsinn.torg.dcis.notifications.ArbitrationTemplates.WithoutJudge
@param WithoutJudge model
@param MessageLocalizer t
# ${t.localize("notification.arbitration.without-judge.subject", model.name())}

${t.localize("notification.arbitration.without-judge.body", model.name())}

@if(model.link() != null)
[${t.localize("notification.arbitration.link")}](${model.link().url()})
@endif
