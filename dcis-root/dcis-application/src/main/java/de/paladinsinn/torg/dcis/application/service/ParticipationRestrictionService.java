/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.BriefingHandlerBlockPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.BriefingHandlerBlock;
import de.paladinsinn.torg.dcis.domain.model.ParticipationRestrictionPolicy;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Reads the participation restrictions of a gaming session from the user profiles, the arbitrations, and the handler
 * blocks of the briefings, and decides them with the {@link ParticipationRestrictionPolicy} (ADR-056, ADR-060). A
 * session reads the profile of each other handler once, so a list of candidates costs one read per handler.
 *
 * @author klenkes74
 * @since 5.0.1
 */
@RequiredArgsConstructor
public class ParticipationRestrictionService implements ParticipationRestrictions {
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final ArbitrationPersistencePort arbitrations;
    @NonNull
    private final BriefingHandlerBlockPersistencePort handlerBlocks;
    @NonNull
    private final ParticipationRestrictionPolicy policy;

    @Override
    public Session session(final UUID briefing, final Collection<UUID> participants) {
        List<UUID> members = participants.stream().filter(Objects::nonNull).distinct().toList();
        Map<UUID, UserProfile> known = new HashMap<>();
        profiles.findAllById(members).forEach(profile -> known.put(profile.getId(), profile));
        Set<ArbitrationBlock> blocks = arbitrations.findActiveBlocksOf(members);
        Set<UUID> blocked = briefing == null ? Set.of() : handlerBlocks.findByBriefing(briefing).stream()
                .map(BriefingHandlerBlock::handler).collect(Collectors.toSet());
        return new ReadSession(members, known, blocks, blocked);
    }

    /** The restrictions of one session; it reads the profile of each other handler once. */
    private final class ReadSession implements Session {
        private final List<UUID> members;
        private final Map<UUID, UserProfile> known;
        private final Set<ArbitrationBlock> blocks;
        private final Set<UUID> blocked;
        private final Map<UUID, Optional<UserProfile>> handlers = new HashMap<>();

        private ReadSession(final List<UUID> members, final Map<UUID, UserProfile> known,
                            final Set<ArbitrationBlock> blocks, final Set<UUID> blocked) {
            this.members = members;
            this.known = known;
            this.blocks = blocks;
            this.blocked = blocked;
        }

        @Override
        public boolean blocks(final UUID handler) {
            if (handler == null) {
                return false;
            }
            Map<UUID, UserProfile> view = new HashMap<>(known);
            handlers.computeIfAbsent(handler, profiles::findById).ifPresent(profile -> view.put(handler, profile));
            return !policy.mayJoin(handler, view, members, blocks, blocked.contains(handler));
        }

        @Override
        public boolean isRestricted() {
            return !policy.mayShare(members, known, blocks, blocked);
        }
    }
}
