/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The participation restrictions of a gaming session (ADR-056, ADR-060): who may not share a briefing or a report with
 * whom. The participants of a session are its commander and the handlers of the operatives with a confirmed
 * registration.
 *
 * <p>A handler is kept out of a session if</p>
 * <ul>
 *     <li>the user profile of the handler is missing, deactivated, or locked;</li>
 *     <li>the blacklist of the handler names a participant, or the blacklist of a participant names the handler;</li>
 *     <li>the handler and a participant form a pair of the arbitration-blocklist of an active arbitration;</li>
 *     <li>the commander, a judge, or an admin blocked the handler from the briefing.</li>
 * </ul>
 *
 * <p>The policy tells only whether a restriction applies, never which one or with whom: the use cases answer with one
 * violation {@link Violation#PARTICIPATION_BLOCKED}, so nobody learns who blocked whom.</p>
 *
 * @author klenkes74
 * @since 5.0.1
 */
public final class ParticipationRestrictionPolicy {
    /**
     * Whether a handler may join the participants of a session.
     *
     * @param handler        the id of the user profile of the handler; {@code null} for an operative without owner, which
     *                       no restriction keeps out.
     * @param profiles       the user profiles of the handler and of the participants by their ids; a missing id stands
     *                       for a missing profile.
     * @param participants   the ids of the user profiles of the participants; {@code null} and the handler are ignored.
     * @param blocks         the entries of the arbitration-blocklists of the active arbitrations.
     * @param handlerBlocked whether the handler is blocked from the briefing.
     * @return {@code true} if no restriction keeps the handler out.
     */
    public boolean mayJoin(final UUID handler, final Map<UUID, UserProfile> profiles,
                           final Collection<UUID> participants, final Set<ArbitrationBlock> blocks,
                           final boolean handlerBlocked) {
        if (handler == null) {
            return true;
        }
        if (handlerBlocked || !isActive(profiles.get(handler))) {
            return false;
        }
        return participants.stream()
                .filter(Objects::nonNull)
                .filter(participant -> !participant.equals(handler))
                .noneMatch(participant -> restricted(handler, participant, profiles, blocks));
    }

    /**
     * Whether the participants may share a session, for example after the date of a briefing changed: every
     * participant has an active user profile, no blacklist names another participant, no pair of participants is on
     * the arbitration-blocklist, and no participant is blocked from the briefing.
     *
     * @param participants    the ids of the user profiles of the participants; {@code null} is ignored.
     * @param profiles        the user profiles of the participants by their ids.
     * @param blocks          the entries of the arbitration-blocklists of the active arbitrations.
     * @param blockedHandlers the handlers blocked from the briefing; empty for a report.
     * @return {@code true} if no restriction applies among the participants.
     */
    public boolean mayShare(final Collection<UUID> participants, final Map<UUID, UserProfile> profiles,
                            final Set<ArbitrationBlock> blocks, final Set<UUID> blockedHandlers) {
        List<UUID> members = participants.stream().filter(Objects::nonNull).distinct().toList();
        if (members.stream().anyMatch(member -> blockedHandlers.contains(member) || !isActive(profiles.get(member)))) {
            return false;
        }
        for (int first = 0; first < members.size(); first++) {
            for (int second = first + 1; second < members.size(); second++) {
                if (restricted(members.get(first), members.get(second), profiles, blocks)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean restricted(final UUID one, final UUID other, final Map<UUID, UserProfile> profiles,
                                      final Set<ArbitrationBlock> blocks) {
        return blacklists(profiles.get(one), other) || blacklists(profiles.get(other), one)
                || blocks.stream().anyMatch(block -> block.isPair(one, other));
    }

    private static boolean blacklists(final UserProfile profile, final UUID other) {
        return profile != null && profile.getBlacklist().contains(other);
    }

    private static boolean isActive(final UserProfile profile) {
        return profile != null && profile.isActive();
    }
}
