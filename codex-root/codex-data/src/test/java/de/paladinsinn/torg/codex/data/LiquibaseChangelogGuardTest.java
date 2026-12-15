/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

class LiquibaseChangelogGuardTest {
    private static final Path CHANGELOG_ROOT = Path.of("src", "main", "resources", "db");
    private static final Path BASELINE_MANIFEST = Path.of("src", "test", "resources", "liquibase-changelog-manifest.sha256");
    private static final Path APPLIED_IDENTITIES = Path.of("src", "test", "resources", "liquibase-changeset-identities.txt");

    /**
     * {@code torg-data-load.yaml} contains copyrighted game data and is only present in local,
     * fully-checked-out working copies (see .gitignore). The public repository checkout does not
     * contain this file, so the baseline entry for it must be ignored whenever the file is absent.
     */
    private static final String OPTIONAL_PROPRIETARY_FILE = "load/torg-data-load.yaml";

    /**
     * Per-publication proprietary data loads (ADR-037) live in git-ignored subdirectories of
     * {@code load/}, e.g. {@code load/alternative-home-rules/alternative-home-rules.yaml}. Like
     * {@link #OPTIONAL_PROPRIETARY_FILE} they are absent from the public repository checkout.
     */
    private static final String OPTIONAL_PROPRIETARY_DIRECTORY_PATTERN = "load/[^/]+/.+";

    /**
     * Data changesets of the catalog (ADR-037), such as the cross-publication corrections, stay in {@code changelog/} but
     * are git-ignored like the proprietary loads. The master changelog includes them with {@code errorIfMissing: false};
     * every file included that way is optional.
     */
    private static final Path MASTER_CHANGELOG = CHANGELOG_ROOT.resolve(Path.of("changelog", "db.changelog-master.yaml"));

    @Test
    void liquibaseYamlFilesMatchTheCapturedBaseline() throws Exception {
        Map<String, String> current = currentManifest();
        Map<String, String> expected = expectedManifest();
        expected.keySet().removeIf(file -> isOptionalProprietary(file) && !current.containsKey(file));

        assertThat(current).isEqualTo(expected);
    }

    @Test
    void proprietaryDataLoadsAreOptional() {
        assertThat(isOptionalProprietary(OPTIONAL_PROPRIETARY_FILE)).isTrue();
        assertThat(isOptionalProprietary("load/alternative-home-rules/alternative-home-rules.yaml")).isTrue();
        assertThat(isOptionalProprietary("load/torg-free-load.yaml")).isFalse();
        assertThat(isOptionalProprietary("changelog/db.changelog-master.yaml")).isFalse();
    }

    @Test
    void catalogDataChangesetsAreOptionalAndTheOthersAreNot() {
        for (int sequence = 1; sequence <= 9; sequence++) {
            assertThat(isOptionalProprietary("changelog/2026-12-15-%03d-migrate.yaml".formatted(sequence))).isTrue();
        }
        assertThat(isOptionalProprietary("changelog/2026-12-13-001-expand.yaml")).isFalse();
    }

    private static boolean isOptionalProprietary(String file) {
        return OPTIONAL_PROPRIETARY_FILE.equals(file)
                || file.matches(OPTIONAL_PROPRIETARY_DIRECTORY_PATTERN)
                || optionallyIncludedChangelogs().contains(file);
    }

    /**
     * Returns the files the master changelog includes with {@code errorIfMissing: false}, relative to {@link #CHANGELOG_ROOT}.
     */
    @SuppressWarnings("unchecked")
    private static Set<String> optionallyIncludedChangelogs() {
        Map<String, Object> master;
        try {
            master = new Yaml().load(Files.readString(MASTER_CHANGELOG));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<Map<String, Object>> entries = (List<Map<String, Object>>) master.getOrDefault("databaseChangeLog", List.of());
        Set<String> optional = new TreeSet<>();
        for (Map<String, Object> entry : entries) {
            Map<String, Object> include = (Map<String, Object>) entry.get("include");
            if (include != null && Boolean.FALSE.equals(include.get("errorIfMissing"))) {
                Path resolved = Path.of("changelog").resolve(String.valueOf(include.get("file"))).normalize();
                optional.add(resolved.toString().replace('\\', '/'));
            }
        }
        return optional;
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
            String file = identity.substring(0, identity.indexOf('|'));
            boolean optionalAndAbsent = isOptionalProprietary(file)
                    && !Files.exists(CHANGELOG_ROOT.resolve(file));
            if (!optionalAndAbsent && !current.contains(identity)) {
                missing.add(identity);
            }
        }

        assertThat(missing).as("applied changeset identities (file|id|author) that were altered or removed").isEmpty();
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
