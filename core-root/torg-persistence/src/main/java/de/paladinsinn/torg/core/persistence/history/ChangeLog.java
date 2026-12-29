/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import jakarta.persistence.EntityManager;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.hibernate.envers.query.AuditQuery;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ReflectionUtils;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reads the change log (ADR-066): the revisions of an audited object, and what a revision changed in it. The changed fields
 * come from the modified flags of Envers, not from a comparison of two revisions: a data load bypasses Envers, and its
 * changes must not appear as the work of the next user.
 *
 * <p>The change log knows no rights. The caller MUST check that the reader sees the object, and MUST remove the fields that
 * the reader does not see on it.</p>
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChangeLog {
    /** The names of the changed fields in a row of {@link #revisionsOf}. */
    private static final int MODIFIED = 3;

    @NonNull
    private final EntityManager entityManager;

    /**
     * Compares an object before and after a revision.
     *
     * @param type     the audited entity.
     * @param id       the id of the object.
     * @param revision the number of the revision, for example of a history entry.
     * @return the change; empty if the revision did not change the object.
     */
    public Optional<ObjectChange> find(final Class<?> type, final Object id, final long revision) {
        return findEntities(type, id, revision).map(change -> {
            List<FieldChange> fields = new ArrayList<>();
            for (Field field : AuditedFields.of(type)) {
                FieldChange values = new FieldChange(field.getName(), AuditedFields.read(field, change.before()),
                        AuditedFields.read(field, change.after()));
                // A new or a removed object has no single changed fields: all of its fields with a value count.
                if (change.fields().contains(field.getName()) && (change.revision().kind() == ChangeKind.CHANGED
                        || values.oldValue() != null || values.newValue() != null)) {
                    fields.add(values);
                }
            }
            return new ObjectChange(change.revision(), change.previousKnown(), fields);
        });
    }

    /**
     * Reads an object before and after a revision, for an application whose access rules need the whole object.
     *
     * @param type     the audited entity.
     * @param id       the id of the object.
     * @param revision the number of the revision.
     * @param <T>      the audited entity.
     * @return the change with both states; empty if the revision did not change the object.
     */
    public <T> Optional<EntityChange<T>> findEntities(final Class<T> type, final Object id, final long revision) {
        AuditReader reader = reader();
        List<?> rows = revisionsOf(reader, type, id).add(AuditEntity.revisionNumber().eq(revision)).getResultList();
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        Object[] row = (Object[]) rows.getFirst();
        ObjectRevision changed = toRevision(row);
        T before = changed.kind() == ChangeKind.CREATED ? null : previous(reader, type, id, revision);
        T after = changed.kind() == ChangeKind.REMOVED ? null : type.cast(row[0]);
        Set<String> fields = changed.kind() == ChangeKind.CHANGED
                ? ((Set<?>) row[MODIFIED]).stream().map(String::valueOf).collect(Collectors.toSet())
                : AuditedFields.of(type).stream().map(Field::getName).collect(Collectors.toSet());
        return Optional.of(new EntityChange<>(changed, changed.kind() == ChangeKind.CREATED || before != null, fields,
                before, after));
    }

    /**
     * Reads the state of an object, for a right that depends on it: whether a reader could see the object at that time.
     *
     * @param type     the audited entity.
     * @param id       the id of the object.
     * @param revision the number of the revision.
     * @return the audited fields with their values in types of the JDK, empty fields as {@code null}; empty if the object did
     *         not exist at the revision or the change log does not know it.
     */
    public Optional<Map<String, Object>> findState(final Class<?> type, final Object id, final long revision) {
        return Optional.ofNullable(reader().find(type, id, revision)).map(entity -> {
            Map<String, Object> state = new LinkedHashMap<>();
            AuditedFields.of(type).forEach(field -> state.put(field.getName(), AuditedFields.read(field, entity)));
            return state;
        });
    }

    /**
     * Compares the members of an object that are entities of their own, for example the blacklist of a user profile, before
     * and after a revision.
     *
     * @param type     the audited entity of the members.
     * @param owner    the field of the entity that names the object.
     * @param ownerId  the id of the object.
     * @param member   the field of the entity that names the member.
     * @param revision the number of the revision.
     * @return the members before and after; empty if the revision did not change them.
     */
    public Optional<FieldChange> findMembers(final Class<?> type, final String owner, final Object ownerId,
                                             final String member, final long revision) {
        AuditReader reader = reader();
        FieldChange change = new FieldChange(member, membersAt(reader, type, owner, ownerId, member, revision - 1),
                membersAt(reader, type, owner, ownerId, member, revision));
        return Objects.equals(change.oldValue(), change.newValue()) ? Optional.empty() : Optional.of(change);
    }

    /**
     * @param type the audited entity.
     * @param id   the id of the object.
     * @param page the number of the page, from zero on.
     * @param size the size of a page.
     * @return a page of the revisions of the object, the newest first.
     */
    public RevisionPage findRevisions(final Class<?> type, final Object id, final int page, final int size) {
        AuditReader reader = reader();
        List<?> rows = revisionsOf(reader, type, id).addOrder(AuditEntity.revisionNumber().desc())
                .setFirstResult(page * size).setMaxResults(size).getResultList();
        Number total = (Number) reader.createQuery().forRevisionsOfEntity(type, false, true)
                .add(AuditEntity.id().eq(id)).addProjection(AuditEntity.revisionNumber().count()).getSingleResult();
        return new RevisionPage(rows.stream().map(row -> toRevision((Object[]) row)).toList(), total.longValue());
    }

    private AuditReader reader() {
        return AuditReaderFactory.get(entityManager);
    }

    /** Each row holds the entity, the revision, its type, and the names of the changed fields. */
    private static AuditQuery revisionsOf(final AuditReader reader, final Class<?> type, final Object id) {
        return reader.createQuery().forRevisionsOfEntityWithChanges(type, true).add(AuditEntity.id().eq(id));
    }

    private static ObjectRevision toRevision(final Object[] row) {
        TorgRevision revision = (TorgRevision) row[1];
        return new ObjectRevision(revision.getId(), revision.getCreated(), revision.getActorProfileId(),
                ChangeKind.of((RevisionType) row[2]));
    }

    /** The state of the object in its last revision before the given one; {@code null} if there is none. */
    private static <T> T previous(final AuditReader reader, final Class<T> type, final Object id, final long revision) {
        Number before = (Number) reader.createQuery().forRevisionsOfEntity(type, false, true)
                .add(AuditEntity.id().eq(id)).add(AuditEntity.revisionNumber().lt(revision))
                .addProjection(AuditEntity.revisionNumber().max()).getSingleResult();
        return before == null ? null : reader.find(type, id, before);
    }

    private static Object membersAt(final AuditReader reader, final Class<?> type, final String owner,
                                    final Object ownerId, final String member, final long revision) {
        if (revision < 1) {
            return null;
        }
        List<?> members = reader.createQuery().forEntitiesAtRevision(type, revision)
                .add(AuditEntity.property(owner).eq(ownerId)).getResultList();
        Field field = Objects.requireNonNull(ReflectionUtils.findField(type, member), member);
        ReflectionUtils.makeAccessible(field);
        return AuditedFields.plain(new HashSet<>(members.stream()
                .map(entry -> AuditedFields.read(field, entry)).toList()));
    }
}
