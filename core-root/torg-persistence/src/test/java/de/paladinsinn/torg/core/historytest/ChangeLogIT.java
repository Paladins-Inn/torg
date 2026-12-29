/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.historytest;

import de.paladinsinn.torg.core.persistence.history.ChangeKind;
import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import de.paladinsinn.torg.core.persistence.history.FieldChange;
import de.paladinsinn.torg.core.persistence.history.HistoryTask;
import de.paladinsinn.torg.core.persistence.history.HistoryWriter;
import de.paladinsinn.torg.core.persistence.history.ObjectChange;
import de.paladinsinn.torg.core.persistence.history.ObjectRevision;
import de.paladinsinn.torg.core.persistence.history.RevisionPage;
import de.paladinsinn.torg.core.persistence.history.Revisions;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The change log with Hibernate Envers (ADR-066) on PostgreSQL, in a schema of its own and with
 * {@code ddl-auto=validate}: the revisions, the actor, the comparison from the modified flags, and the removal of an actor.
 */
@SpringBootTest(classes = ChangeLogTestApplication.class, properties = {
        "spring.datasource.hikari.schema=sample",
        "spring.jpa.properties.hibernate.default_schema=sample",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.open-in-view=false",
        "spring.liquibase.change-log=classpath:db/changelog/history-test/master.yaml",
        "spring.liquibase.default-schema=sample",
        "spring.liquibase.liquibase-schema=sample"
})
class ChangeLogIT {
    private static final UUID ACTOR = UUID.fromString("00000000-0000-4000-8000-000000000001");

    @PersistenceContext
    private EntityManager entityManager;
    @Autowired
    private TransactionTemplate transactions;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ChangeLog changes;
    @Autowired
    private Revisions revisions;
    private final UUID id = UUID.randomUUID();

    @AfterEach
    void nobodyActs() {
        ChangeLogTestApplication.actor = null;
    }

    /** Runs an action and returns the number of its revision. */
    private Long revisionOf(final Runnable action) {
        Supplier<Long> revision = transactions.execute(status -> {
            action.run();
            return revisions.current();
        });
        return revision.get();
    }

    private Long create(final Consumer<SampleObject> state) {
        return revisionOf(() -> {
            SampleObject object = new SampleObject(id, "SYN one");
            state.accept(object);
            entityManager.persist(object);
        });
    }

    private Long change(final Consumer<SampleObject> change) {
        return revisionOf(() -> change.accept(entityManager.find(SampleObject.class, id)));
    }

    private ObjectChange changeAt(final long revision) {
        return changes.find(SampleObject.class, id, revision).orElseThrow();
    }

    @Test
    void theTablesLieInTheSchemaOfTheApplication() {
        assertThat(jdbc.queryForList("SELECT DISTINCT table_schema FROM information_schema.tables"
                + " WHERE table_name IN ('torg_revision', 'sample_object_aud')", String.class)).containsExactly("sample");
    }

    @Test
    void aNewObjectHasOnlyValuesAfter() {
        ChangeLogTestApplication.actor = ACTOR;
        Instant before = Instant.now();

        long revision = create(object -> {
            object.secret = "SYN secret";
            object.state = SampleObject.State.OPEN;
            object.picture = new SampleObject.Picture(null, null);
            object.tags.addAll(Set.of("b", "a"));
        });

        ObjectChange change = changeAt(revision);
        assertThat(change.revision().revision()).isEqualTo(revision);
        assertThat(change.revision().actor()).isEqualTo(ACTOR);
        assertThat(change.revision().kind()).isEqualTo(ChangeKind.CREATED);
        assertThat(change.revision().created()).isBetween(before.minusSeconds(1), Instant.now().plusSeconds(1));
        assertThat(change.previousKnown()).isTrue();
        assertThat(change.fields()).containsExactly(new FieldChange("name", null, "SYN one"),
                new FieldChange("state", null, "OPEN"), new FieldChange("tags", null, List.of("a", "b")));
    }

    @Test
    void anApplicationGetsTheWholeObjectBeforeAndAfter() {
        long created = create(object -> { });
        long changed = change(object -> object.name = "SYN two");

        var creation = changes.findEntities(SampleObject.class, id, created).orElseThrow();
        assertThat(creation.before()).isNull();
        assertThat(creation.previousKnown()).isTrue();
        assertThat(creation.fields()).contains("name", "deleted").doesNotContain("secret", "helper");
        var change = changes.findEntities(SampleObject.class, id, changed).orElseThrow();
        assertThat(change.fields()).containsExactly("name");
        assertThat(change.before().name).isEqualTo("SYN one");
        assertThat(change.after().name).isEqualTo("SYN two");
        assertThat(changes.findEntities(SampleObject.class, UUID.randomUUID(), changed)).isEmpty();
    }

    @Test
    void aChangeNamesTheChangedFieldsWithTheirValuesBeforeAndAfter() {
        UUID image = UUID.randomUUID();
        Instant deleted = Instant.parse("2026-12-28T10:00:00Z");
        create(object -> {
            object.members.add(new SampleObject.Member("p1", SampleObject.State.OPEN));
            object.lines.addAll(List.of("z", "a"));
            object.texts.put("en", "one");
        });

        ObjectChange change = changeAt(change(object -> {
            object.name = "SYN two";
            object.modified = Instant.now();
            object.deleted = deleted;
            object.picture = new SampleObject.Picture(image, "alt");
            object.members.clear();
            // Equal to the former member, with another state.
            object.members.add(new SampleObject.Member("p1", SampleObject.State.DONE));
            object.lines.add("m");
            object.texts.put("de", "eins");
        }));

        assertThat(change.revision().kind()).isEqualTo(ChangeKind.CHANGED);
        assertThat(change.revision().actor()).isNull();
        assertThat(change.previousKnown()).isTrue();
        assertThat(change.fields()).containsExactly(new FieldChange("name", "SYN one", "SYN two"),
                new FieldChange("picture", null, Map.of("image", image, "alt", "alt")),
                new FieldChange("members", List.of(Map.of("person", "p1", "state", "OPEN")),
                        List.of(Map.of("person", "p1", "state", "DONE"))),
                new FieldChange("lines", List.of("z", "a"), List.of("z", "a", "m")),
                new FieldChange("texts", Map.of("en", "one"), Map.of("de", "eins", "en", "one")),
                new FieldChange("deleted", null, deleted));
    }

    @Test
    void theChangeOfADataLoadDoesNotAppearAsTheWorkOfTheNextUser() {
        create(object -> { });
        jdbc.update("UPDATE sample.sample_object SET state = 'DONE' WHERE id = ?", id);

        assertThat(changeAt(change(object -> object.name = "SYN two")).fields())
                .extracting(FieldChange::field).containsExactly("name");
    }

    @Test
    void anObjectWithoutFormerRevisionHasNoKnownStateBefore() {
        jdbc.update("INSERT INTO sample.sample_object (id, version, name) VALUES (?, 0, 'SYN loaded')", id);

        ObjectChange change = changeAt(change(object -> object.name = "SYN two"));

        assertThat(change.previousKnown()).isFalse();
        assertThat(change.fields()).containsExactly(new FieldChange("name", null, "SYN two"));
    }

    @Test
    void aRemovedObjectHasOnlyValuesBefore() {
        create(object -> object.state = SampleObject.State.DONE);

        ObjectChange change = changeAt(change(object -> entityManager.remove(object)));

        assertThat(change.revision().kind()).isEqualTo(ChangeKind.REMOVED);
        assertThat(change.fields()).containsExactly(new FieldChange("name", "SYN one", null),
                new FieldChange("state", "DONE", null));
    }

    @Test
    void anActionThatChangesNoAuditedFieldHasNoRevision() {
        long first = create(object -> { });
        int before = jdbc.queryForObject("SELECT count(*) FROM sample.torg_revision", Integer.class);

        assertThat(change(object -> object.secret = "SYN other")).isNull();
        assertThat(revisions.current().get()).as("without a transaction").isNull();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM sample.torg_revision", Integer.class)).isEqualTo(before);
        assertThat(changes.find(SampleObject.class, id, first + 1000)).isEmpty();
        assertThat(changes.find(SampleObject.class, UUID.randomUUID(), first)).isEmpty();
    }

    @Test
    void theRevisionOfALegalEntryIsKnownWithinTheTransaction() {
        Long[] reserved = new Long[2];
        Long revision = revisionOf(() -> {
            entityManager.persist(new SampleObject(id, "SYN one"));
            reserved[0] = revisions.reserved();
            entityManager.flush();
            // The erasures clear the persistence context after their bulk statements.
            entityManager.clear();
            reserved[1] = revisions.reserved();
        });

        assertThat(revision).isNotNull().isEqualTo(reserved[0]).isEqualTo(reserved[1]);
        assertThat(changeAt(revision).fields()).hasSize(1);
        assertThatThrownBy(() -> revisions.reserved()).as("not without a transaction")
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void theRevisionsOfAnObjectArePaged() {
        long first = create(object -> { });
        long second = change(object -> object.name = "SYN two");
        long third = change(object -> object.name = "SYN three");

        RevisionPage page = changes.findRevisions(SampleObject.class, id, 0, 2);

        assertThat(page.total()).isEqualTo(3);
        assertThat(page.content()).extracting(ObjectRevision::revision).containsExactly(third, second);
        assertThat(changes.findRevisions(SampleObject.class, id, 1, 2).content())
                .extracting(ObjectRevision::revision).containsExactly(first);
        assertThat(changes.findState(SampleObject.class, id, second).orElseThrow()).containsEntry("name", "SYN two")
                .containsEntry("deleted", null).doesNotContainKey("secret");
        assertThat(changes.findState(SampleObject.class, UUID.randomUUID(), second)).isEmpty();
    }

    @Test
    void membersOfTheirOwnAreComparedTogether() {
        long first = revisionOf(() -> List.of("a", "b").forEach(target ->
                entityManager.persist(new SampleLink(id, target))));
        long second = revisionOf(() -> {
            entityManager.remove(entityManager.find(SampleLink.class, new SampleLink.Key(id, "a")));
            entityManager.persist(new SampleLink(id, "c"));
        });
        long other = revisionOf(() -> entityManager.persist(new SampleLink(UUID.randomUUID(), "a")));

        assertThat(changes.findMembers(SampleLink.class, "owner", id, "target", first))
                .contains(new FieldChange("target", null, List.of("a", "b")));
        assertThat(changes.findMembers(SampleLink.class, "owner", id, "target", second))
                .contains(new FieldChange("target", List.of("a", "b"), List.of("b", "c")));
        assertThat(changes.findMembers(SampleLink.class, "owner", id, "target", other)).isEmpty();
        assertThat(changes.findMembers(SampleLink.class, "owner", id, "target", 0)).as("nothing before the first").isEmpty();
        assertThatNullPointerException().isThrownBy(() ->
                changes.findMembers(SampleLink.class, "owner", id, "unknown", first));
    }

    @Test
    void aPurgedProfileLeavesEveryRevision() {
        ChangeLogTestApplication.actor = UUID.randomUUID();
        long revision = create(object -> { });
        ChangeLogTestApplication.actor = ACTOR;
        long kept = change(object -> object.name = "SYN two");

        assertThat(revisions.removeActors(List.of(changeAt(revision).revision().actor()))).isEqualTo(1);

        assertThat(changeAt(revision).revision().actor()).isNull();
        assertThat(changeAt(kept).revision().actor()).isEqualTo(ACTOR);
    }

    @Test
    void theHistoryWriterHandsTheRevisionOfTheActionToItsEntries() {
        List<Long> stored = new ArrayList<>();
        HistoryWriter writer = HistoryWriter.builder().transactions(transactions).meters(new SimpleMeterRegistry())
                .toasts(toast -> { }).currentUser(user -> false).executor(Runnable::run).pause(duration -> true)
                .nanoTime(System::nanoTime).revisions(revisions::current).build();
        HistoryTask task = new RecordingTask(stored);

        Long revision = revisionOf(() -> {
            writer.write(task);
            entityManager.persist(new SampleObject(id, "SYN one"));
        });
        transactions.executeWithoutResult(status -> writer.write(task));
        writer.write(task);

        assertThat(stored).isEqualTo(Arrays.asList(revision, null, null));
        assertThat(revision).isNotNull();
    }

    private record RecordingTask(List<Long> stored) implements HistoryTask {
        @Override
        public Instant occurredAt() {
            return Instant.EPOCH;
        }

        @Override
        public UUID actor() {
            return null;
        }

        @Override
        public List<Line> lines() {
            return List.of(new Line(ACTOR, "syn", "CHANGED"));
        }

        @Override
        public void store(final Instant time, final Long revision) {
            stored.add(revision);
        }
    }

    @Test
    void anErasureAtTheEndReachesTheAuditRowsOfItsOwnTransaction() {
        create(object -> { });
        Runnable erasure = () -> entityManager.createNativeQuery("DELETE FROM sample.sample_object_aud WHERE id = :id")
                .setParameter("id", id).executeUpdate();

        transactions.executeWithoutResult(status -> {
            entityManager.persist(new SampleObject(UUID.randomUUID(), "SYN other"));
            entityManager.remove(entityManager.find(SampleObject.class, id));
            revisions.afterAuditRows(erasure);
        });

        assertThat(jdbc.queryForObject("SELECT count(*) FROM sample.sample_object_aud WHERE id = ?", Integer.class, id))
                .isZero();
        assertThatThrownBy(() -> revisions.afterAuditRows(erasure)).as("not without a transaction")
                .isInstanceOf(IllegalTransactionStateException.class);
    }
}
