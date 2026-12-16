/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.opendata;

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
 * Changelog guard of {@code codex-data-open} (ADR-047): the changelog and data files of this module match the
 * captured SHA-256 manifest, and every recorded changeset identity (file, id, author) still exists. The identity list
 * is append-only. This module guards only its own files; {@code codex-data} guards the schema.
 */
class OpenDataChangelogGuardTest {
    private static final Path CHANGELOG_ROOT = Path.of("src", "main", "resources", "db");
    private static final Path MANIFEST = Path.of("src", "test", "resources", "liquibase-changelog-manifest.sha256");
    private static final Path IDENTITIES = Path.of("src", "test", "resources", "liquibase-changeset-identities.txt");

    @Test
    void changelogAndDataFilesMatchTheCapturedManifest() throws IOException {
        Map<String, String> expected = new LinkedHashMap<>();
        for (String line : Files.readAllLines(MANIFEST)) {
            if (!line.isBlank()) {
                expected.put(line.substring(64).trim(), line.substring(0, 64));
            }
        }

        assertThat(currentManifest()).isEqualTo(expected);
    }

    @Test
    void recordedChangesetIdentitiesNeverChange() throws IOException {
        Set<String> current = currentIdentities();
        List<String> recorded = Files.readAllLines(IDENTITIES).stream()
                .map(String::trim)
                .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                .toList();

        assertThat(recorded).isNotEmpty();
        assertThat(current).containsAll(recorded);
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
