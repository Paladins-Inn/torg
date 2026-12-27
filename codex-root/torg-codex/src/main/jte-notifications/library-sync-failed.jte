<%-- Copyright (c) 2026 Roland T. Lichti
     SPDX-License-Identifier: AGPL-3.0-or-later --%>
<%-- The failed background library sync of a user profile (ADR-023, ADR-055). The Torg Codex UI is English (ADR-044),
     so the message is English and does not use the localizer. --%>
@import de.paladinsinn.torg.core.i18n.MessageLocalizer
@import de.paladinsinn.torg.codex.notifications.LibrarySyncTemplates.Failed
@param Failed model
@param MessageLocalizer t
@if(model.reauthRequired())
# Torg Codex: please sign in again

Your DriveThruRPG session ended while the Torg Codex loaded your library, so your purchased publications are not loaded. Please sign in again to load them.
@else
# Torg Codex: your library was not loaded

The Torg Codex could not load your DriveThruRPG library, so your purchased publications are not loaded. Please sign in again later to load them.
@endif

@if(model.link() != null)
[Sign in to the Torg Codex](${model.link().url()})
@endif
