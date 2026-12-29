/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.testdata;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Order guard of the test master changelog (ADR-047): it includes the changesets of the schema master of
 * {@code codex-data} completely and in the same order, and the synthetic data follows after the last schema
 * changeset. The guard expands the includes like Liquibase and compares the changeset identities (file, id, author).
 */
class TestMasterOrderGuardTest {
    private static final String SCHEMA_MASTER = "db/changelog/codex-schema.changelog-master.yaml";
    private static final String TEST_MASTER = "db/changelog/codex-test.changelog-master.yaml";

    @Test
    void theTestMasterStartsWithAllSchemaChangesetsInTheirOrder() {
        List<String> schema = expand(SCHEMA_MASTER);
        List<String> test = expand(TEST_MASTER);

        assertThat(schema).contains("db/changelog/2026-12-17-001-baseline.yaml|2026-12-17-001-baseline|paladins-inn")
                .noneMatch(identity -> identity.contains("2026-12-17-002-contract"));
        assertThat(test).hasSizeGreaterThan(schema.size());
        assertThat(test.subList(0, schema.size())).isEqualTo(schema);
        assertThat(test.subList(schema.size(), test.size() - 1))
                .allSatisfy(identity -> assertThat(identity).startsWith("db/testdata/"));
        assertThat(test).last().asString()
                .as("the version tag of codex-data-test is the last changeset of the test master (ADR-047)")
                .isEqualTo("db/changelog/codex-data-test-version.yaml|codex-data-test-version|paladins-inn");
    }

    @Test
    void anOptionalIncludeThatIsMissingKeepsItsPlaceInTheOrder() {
        List<String> schema = expand(SCHEMA_MASTER);

        assertThat(schema.subList(schema.size() - 11, schema.size() - 1)).containsExactly(
                "optional:db/changelog/torg-images/torg-images.changelog.yaml",
                "optional:db/changelog/torg-security/torg-security.changelog.yaml",
                "db/changelog/2026-12-25-001-expand.yaml|2026-12-25-001-expand|paladins-inn",
                "db/changelog/2026-12-25-002-migrate.yaml|2026-12-25-002-migrate|paladins-inn",
                "db/changelog/2026-12-25-003-migrate.yaml|2026-12-25-003-migrate|paladins-inn",
                "db/changelog/2026-12-27-001-migrate.yaml|2026-12-27-001-migrate|paladins-inn",
                "db/changelog/2026-12-29-001-expand.yaml|2026-12-29-001-expand|paladins-inn",
                "db/changelog/2026-12-29-301-expand.yaml|2026-12-29-301-expand|paladins-inn",
                "db/changelog/2026-12-29-303-expand.yaml|2026-12-29-303-expand|paladins-inn",
                "db/changelog/2026-12-29-302-migrate.yaml|2026-12-29-302-migrate|paladins-inn");
        assertThat(schema).last().asString()
                .as("the version tag of codex-data is the last changeset of the schema master (ADR-047)")
                .isEqualTo("db/changelog/codex-data-version.yaml|codex-data-version|paladins-inn");
    }

    @Test
    void aMissingMandatoryChangelogFails() {
        assertThatThrownBy(() -> expand("db/changelog/no-such-changelog.yaml"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no-such-changelog.yaml");
    }

    /**
     * Expands a changelog into the identities of its changesets in execution order. A missing include with
     * {@code errorIfMissing: false} stays in the list as {@code optional:<path>}, so its position is compared too.
     */
    @SuppressWarnings("unchecked")
    static List<String> expand(final String path) {
        Map<String, Object> changelog = load(path);
        if (changelog == null) {
            throw new IllegalStateException("changelog not found on the class path: " + path);
        }
        List<String> identities = new ArrayList<>();
        for (Map<String, Object> entry : (List<Map<String, Object>>) changelog.get("databaseChangeLog")) {
            Map<String, Object> changeSet = (Map<String, Object>) entry.get("changeSet");
            Map<String, Object> include = (Map<String, Object>) entry.get("include");
            if (changeSet != null) {
                identities.add(path + "|" + changeSet.get("id") + "|" + changeSet.get("author"));
            } else if (include != null) {
                String included = resolve(path, include);
                if (Boolean.FALSE.equals(include.get("errorIfMissing")) && load(included) == null) {
                    identities.add("optional:" + included);
                } else {
                    identities.addAll(expand(included));
                }
            }
        }
        return identities;
    }

    private static String resolve(final String parent, final Map<String, Object> include) {
        String file = String.valueOf(include.get("file"));
        if (Boolean.TRUE.equals(include.get("relativeToChangelogFile"))) {
            return Path.of(parent).resolveSibling(file).normalize().toString().replace('\\', '/');
        }
        return file.startsWith("classpath:") ? file.substring("classpath:".length()) : file;
    }

    private static Map<String, Object> load(final String path) {
        try (InputStream stream = TestMasterOrderGuardTest.class.getClassLoader().getResourceAsStream(path)) {
            return stream == null ? null : new Yaml().load(stream);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
