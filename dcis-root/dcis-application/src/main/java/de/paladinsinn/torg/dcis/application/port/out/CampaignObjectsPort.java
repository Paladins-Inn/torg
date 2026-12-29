/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;

import java.util.List;

/**
 * Driven port: all active data objects with a Core Earth Date, in every faction (ADR-062).
 *
 * @author klenkes74
 * @since 4.4.0
 */
public interface CampaignObjectsPort {
    /** @return the missions that are not deleted. */
    List<Mission> missions();

    /** @return the briefings that are not deleted. */
    List<Briefing> briefings();

    /** @return the debriefs that are not deleted. */
    List<Debrief> debriefs();

    /** @return the notes to operatives that are not deleted. */
    List<NoteToOperatives> notes();

    /** @return the reports that are not deleted. */
    List<Report> reports();

    /** @return the decision points that are not deleted. */
    List<DecisionPoint> decisionPoints();
}
