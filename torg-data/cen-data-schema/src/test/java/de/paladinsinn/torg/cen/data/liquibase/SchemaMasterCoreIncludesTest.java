/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.liquibase;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The schema master of CEN includes the changelogs of the shared core modules (ADR-047): the image function (ADR-042),
 * the system information (ADR-059), and the user profiles (ADR-064). They are optional, because the core modules are
 * not on the class path of the data modules, and each of them exists in its core module.
 */
class SchemaMasterCoreIncludesTest {
    private static final Path MASTER =
            Path.of("src", "main", "resources", "db", "changelog", "cen-schema.changelog-master.yaml");
    private static final Path CORE = Path.of("..", "..", "core-root");

    @Test
    @SuppressWarnings("unchecked")
    void theChangelogsOfTheCoreModulesAreOptionalIncludes() throws IOException {
        Map<String, Object> master = new Yaml().load(Files.readString(MASTER));
        List<String> optional = ((List<Map<String, Object>>) master.get("databaseChangeLog")).stream()
                .map(entry -> (Map<String, Object>) entry.get("include")).filter(Objects::nonNull)
                .filter(include -> Boolean.FALSE.equals(include.get("errorIfMissing")))
                .map(include -> include.get("file").toString()).toList();

        assertThat(optional).containsExactly("db/changelog/torg-images/torg-images.changelog.yaml",
                "db/changelog/torg-system-information/torg-system-information.changelog.yaml",
                "db/changelog/torg-security/torg-security.changelog.yaml");
        assertThat(optional).allMatch(file -> Files.exists(CORE.resolve(Path.of("torg-content", "src", "main",
                "resources", file))) || Files.exists(CORE.resolve(Path.of("torg-security", "src", "main", "resources",
                file))));
    }
}
