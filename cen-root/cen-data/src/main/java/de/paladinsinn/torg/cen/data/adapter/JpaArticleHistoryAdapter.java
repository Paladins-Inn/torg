/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.adapter;

import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Kind;
import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Revision;
import de.paladinsinn.torg.cen.application.port.in.ArticleHistoryQuery.Revisions;
import de.paladinsinn.torg.cen.application.port.out.ArticleHistoryPort;
import de.paladinsinn.torg.cen.data.mapper.ArticleEntityMapper;
import de.paladinsinn.torg.cen.data.model.ArticleEntity;
import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Reads the change log of the articles (ADR-066).
 */
@Transactional(readOnly = true)
public class JpaArticleHistoryAdapter implements ArticleHistoryPort {
    /** The fields of the entity that an editor may see; every other field stays hidden. */
    private static final Map<String, Part> PARTS = Map.of("state", Part.STATE, "notice", Part.NOTICE, "released",
            Part.RELEASED, "withdrawn", Part.WITHDRAWN, "titleImage", Part.TITLE_IMAGE, "images", Part.IMAGES,
            "variants", Part.VARIANTS);

    private final ChangeLog changeLog;
    private final ArticleEntityMapper mapper;

    /**
     * @param changeLog the change log.
     * @param mapper    the mapper of the articles.
     */
    public JpaArticleHistoryAdapter(final ChangeLog changeLog, final ArticleEntityMapper mapper) {
        this.changeLog = Objects.requireNonNull(changeLog, "changeLog");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    @Override
    public Revisions revisions(final UUID article, final int page, final int size) {
        var found = changeLog.findRevisions(ArticleEntity.class, article, page, size);
        return new Revisions(found.content().stream().map(revision -> new Revision(revision.revision(),
                revision.created(), revision.actor(), Kind.valueOf(revision.kind().name()))).toList(), found.total());
    }

    @Override
    public Optional<RecordedChange> change(final UUID article, final long revision) {
        return changeLog.findEntities(ArticleEntity.class, article, revision).map(change -> new RecordedChange(
                change.previousKnown(),
                change.fields().stream().filter(PARTS::containsKey).map(PARTS::get).collect(Collectors.toSet()),
                mapper.toDomain(change.before()), mapper.toDomain(change.after())));
    }
}
