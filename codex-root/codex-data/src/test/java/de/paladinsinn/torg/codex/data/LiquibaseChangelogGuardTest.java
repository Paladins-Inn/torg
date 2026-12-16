/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Changelog guard of {@code codex-data} (ADR-047): the schema changelogs of this module match the captured SHA-256
 * manifest, and every recorded changeset identity (file, id, author) still exists. Liquibase identifies a changeset
 * by file, id, and author, and its checksum covers the included SQL files, so an applied changeset never changes
 * (constitution, section IV). The module holds the schema only: the manifest lists every file below {@code db/}, so
 * a data file or a protected changelog in this module fails the guard. The identity list is append-only.
 */
class LiquibaseChangelogGuardTest {
    private static final Path CHANGELOG_ROOT = Path.of("src", "main", "resources", "db");
    private static final Path BASELINE_MANIFEST = Path.of("src", "test", "resources", "liquibase-changelog-manifest.sha256");
    private static final Path APPLIED_IDENTITIES = Path.of("src", "test", "resources", "liquibase-changeset-identities.txt");

    @Test
    void schemaChangelogsMatchTheCapturedBaseline() throws IOException {
        Map<String, String> expected = new LinkedHashMap<>();
        for (String line : Files.readAllLines(BASELINE_MANIFEST)) {
            if (!line.isBlank()) {
                String normalized = line.trim();
                expected.put(normalized.substring(64), normalized.substring(0, 64));
            }
        }

        assertThat(currentManifest()).isEqualTo(expected);
    }

    @Test
    void appliedChangesetIdentitiesNeverChange() throws IOException {
        List<String> recorded = Files.readAllLines(APPLIED_IDENTITIES).stream()
                .map(String::trim)
                .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                .toList();

        assertThat(recorded).isNotEmpty();
        assertThat(currentIdentities())
                .as("applied changeset identities (file|id|author) that were altered or removed")
                .containsAll(recorded);
    }

    @SuppressWarnings("unchecked")
    private static Set<String> currentIdentities() throws IOException {
        Set<String> identities = new TreeSet<>();
        try (var stream = Files.walk(CHANGELOG_ROOT)) {
            for (Path path : stream.filter(file -> file.toString().endsWith(".yaml")).toList()) {
                Map<String, Object> changelog = new Yaml().load(Files.readString(path));
                for (Map<String, Object> entry : (List<Map<String, Object>>) changelog.get("databaseChangeLog")) {
                    Map<String, Object> changeSet = (Map<String, Object>) entry.get("changeSet");
                    if (changeSet != null) {
                        identities.add(name(path) + "|" + changeSet.get("id") + "|" + changeSet.get("author"));
                    }
                }
            }
        }
        return identities;
    }

    private static Map<String, String> currentManifest() throws IOException {
        Map<String, String> manifest = new LinkedHashMap<>();
        try (var stream = Files.walk(CHANGELOG_ROOT)) {
            for (Path path : stream.filter(Files::isRegularFile).sorted().toList()) {
                manifest.put(name(path), sha256(Files.readAllBytes(path)));
            }
        }
        return manifest;
    }

    private static String name(final Path path) {
        return CHANGELOG_ROOT.relativize(path).toString().replace('\\', '/');
    }

    private static String sha256(final byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
