<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
@import de.paladinsinn.torg.core.notifications.templates.TestModels.Welcome
@import de.paladinsinn.torg.core.i18n.MessageLocalizer
@param Welcome model
@param MessageLocalizer t
# ${t.localize("welcome.subject", model.faction())}

${t.localize("welcome.greeting", model.name())}

- **${model.name()}**: ${model.points()}
- [${t.localize("welcome.link")}](${model.link().url()})
