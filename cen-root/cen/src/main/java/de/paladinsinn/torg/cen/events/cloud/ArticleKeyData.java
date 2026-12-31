/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events.cloud;

import de.paladinsinn.torg.cen.domain.SourceKind;

import java.util.UUID;

/**
 * The data of the events {@code cen.article.withdrawn} and {@code cen.article.deleted} (event catalogue): only the
 * identifiers of the article that readers no longer see.
 *
 * @param id      the id of the article; also {@code ce-subject}.
 * @param version the version of the article at the withdrawal or the deletion.
 * @param faction the slug of the faction of the article.
 * @param kind    the kind of the source object.
 * @param source  the DCIS id of the source object.
 */
public record ArticleKeyData(UUID id, int version, String faction, SourceKind kind, UUID source) {
}
