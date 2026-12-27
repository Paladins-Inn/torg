/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.open;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the immutability of applied Liquibase changesets of this module (constitution Principle IV, ADR-011, ADR-047).
 * Each module guards only its own files; the schema is guarded in dcis-data-schema.
 */
class ChangelogGuardTest {
    private static final Path CHANGELOG_ROOT = Path.of("src", "main", "resources", "db");
    private static final Path BASELINE_MANIFEST = Path.of("src", "test", "resources", "liquibase-changelog-manifest.sha256");
    private static final Path APPLIED_IDENTITIES = Path.of("src", "test", "resources", "liquibase-changeset-identities.txt");
    private static final String VERSION_CHANGESET = "dcis-data-open-version";
    private static final Pattern VERSION_LABEL = Pattern.compile("dcis-data-open-\\d+\\.\\d+\\.\\d+");

    @Test
    void liquibaseYamlFilesMatchTheCapturedBaseline() throws Exception {
        Map<String, String> current = currentManifest();
        Map<String, String> expected = expectedManifest();

        assertThat(current).isEqualTo(expected);
    }

    /**
     * Liquibase identifies a changeset by file, id and author. Changing any of them for an applied
     * changeset makes existing databases run it again (constitution Principle IV), so every
     * recorded identity must still exist unchanged. The list is append-only.
     */
    @Test
    void appliedChangesetIdentitiesNeverChange() throws IOException {
        Set<String> current = currentIdentities();
        Set<String> missing = new TreeSet<>();
        for (String line : Files.readAllLines(APPLIED_IDENTITIES)) {
            String identity = line.trim();
            if (identity.isEmpty() || identity.startsWith("#")) {
                continue;
            }
            if (!current.contains(identity)) {
                missing.add(identity);
            }
        }

        assertThat(missing).as("applied changeset identities (file|id|author) that were altered or removed").isEmpty();
    }

    @Test
    void everyChangesetCarriesTheVersionLabelOfTheModule() throws IOException {
        Map<String, Object> unlabelled = new LinkedHashMap<>();
        for (Map<String, Object> changeSet : changeSets()) {
            Object labels = changeSet.get("labels");
            if (!VERSION_CHANGESET.equals(changeSet.get("id"))
                    && (labels == null || !VERSION_LABEL.matcher(labels.toString()).matches())) {
                unlabelled.put(String.valueOf(changeSet.get("id")), labels);
            }
        }

        assertThat(unlabelled).as("changesets without the label dcis-data-open-<version> (ADR-047)").isEmpty();
    }

    /**
     * Liquibase sets the default schema for the changes of a changeset only. A {@code sqlCheck} runs without it, so it
     * finds no table in the database updater, although it works with a schema in the URL as in the tests (ADR-047).
     */
    @Test
    void noPreconditionQueriesATableWithoutItsSchema() throws IOException {
        assertThat(changeSets()).filteredOn(changeSet -> String.valueOf(changeSet.get("preConditions")).contains("sqlCheck"))
                .extracting(changeSet -> changeSet.get("id")).as("changesets with a sqlCheck").isEmpty();
    }

    @Test
    void theVersionChangesetTagsTheDatabaseWithTheModuleVersion() throws IOException {
        assertThat(changeSets()).filteredOn(changeSet -> VERSION_CHANGESET.equals(changeSet.get("id")))
                .singleElement()
                .satisfies(changeSet -> {
                    assertThat(changeSet.get("runOnChange")).isEqualTo(Boolean.TRUE);
                    assertThat(changeSet.get("changes").toString()).contains("tag=dcis-data-open-${dcis-data-open.version}");
                });
        assertThat(Files.readString(CHANGELOG_ROOT.resolve("changelog/dcis-data-open-version.properties")))
                .containsPattern("(?m)^dcis-data-open\\.version=\\d+\\.\\d+\\.\\d+(-SNAPSHOT)?$");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> changeSets() throws IOException {
        List<Map<String, Object>> changeSets = new ArrayList<>();
        try (var stream = Files.walk(CHANGELOG_ROOT)) {
            for (Path path : stream.filter(Files::isRegularFile).filter(file -> file.toString().endsWith(".yaml")).sorted().toList()) {
                Map<String, Object> changelog = new Yaml().load(Files.readString(path));
                for (Map<String, Object> entry : (List<Map<String, Object>>) changelog.getOrDefault("databaseChangeLog", List.of())) {
                    Map<String, Object> changeSet = (Map<String, Object>) entry.get("changeSet");
                    if (changeSet != null) {
                        changeSets.add(changeSet);
                    }
                }
            }
        }
        return changeSets;
    }

    @SuppressWarnings("unchecked")
    private Set<String> currentIdentities() throws IOException {
        Set<String> identities = new TreeSet<>();
        try (var stream = Files.walk(CHANGELOG_ROOT)) {
            for (Path path : stream.filter(Files::isRegularFile).filter(file -> file.toString().endsWith(".yaml")).toList()) {
                String file = CHANGELOG_ROOT.relativize(path).toString().replace('\\', '/');
                Map<String, Object> changelog = new Yaml().load(Files.readString(path));
                List<Map<String, Object>> entries = (List<Map<String, Object>>) changelog.getOrDefault("databaseChangeLog", List.of());
                for (Map<String, Object> entry : entries) {
                    Map<String, Object> changeSet = (Map<String, Object>) entry.get("changeSet");
                    if (changeSet != null) {
                        identities.add(file + "|" + changeSet.get("id") + "|" + changeSet.get("author"));
                    }
                }
            }
        }
        return identities;
    }

    private Map<String, String> expectedManifest() throws IOException {
        Map<String, String> manifest = new LinkedHashMap<>();
        for (String line : Files.readAllLines(BASELINE_MANIFEST)) {
            if (line.isBlank()) {
                continue;
            }
            String normalized = line.trim();
            manifest.put(normalized.substring(64), normalized.substring(0, 64));
        }
        return manifest;
    }

    private Map<String, String> currentManifest() throws IOException, NoSuchAlgorithmException {
        Map<String, String> manifest = new LinkedHashMap<>();
        try (var stream = Files.walk(CHANGELOG_ROOT)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".yaml"))
                    .sorted()
                    .forEach(path -> manifest.put(
                            CHANGELOG_ROOT.relativize(path).toString().replace('\\', '/'),
                            sha256(path)));
        }
        return manifest;
    }

    private String sha256(Path path) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(Files.readAllBytes(path));
            StringBuilder builder = new StringBuilder();
            for (byte value : hash) {
                builder.append(String.format("%02x", value));
            }
            return builder.toString();
        } catch (IOException | NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Unable to hash " + path, exception);
        }
    }
}
