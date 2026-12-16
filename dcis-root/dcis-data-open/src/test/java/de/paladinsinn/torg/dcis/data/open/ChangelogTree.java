/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.open;

import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Expands a Liquibase master changelog from the classpath into the ordered identities (<code>file|id</code>) of all its
 * changesets. The file names are the ones Liquibase records in DATABASECHANGELOG: <code>include</code> entries without
 * <code>relativeToChangelogFile</code> keep their path, relative entries resolve against the including file.
 */
final class ChangelogTree {
    private ChangelogTree() {
    }

    /**
     * @param master the classpath path of the master changelog, for example <code>db/changelog/x.yaml</code>
     * @return the identities <code>file|id</code> of all changesets in execution order
     */
    static List<String> changesets(final String master) throws IOException {
        List<String> result = new ArrayList<>();
        expand(master, result);
        return result;
    }

    @SuppressWarnings("unchecked")
    private static void expand(final String file, final List<String> result) throws IOException {
        Map<String, Object> changelog;
        try (InputStream stream = ChangelogTree.class.getClassLoader().getResourceAsStream(file)) {
            if (stream == null) {
                throw new IOException("Changelog not on the classpath: " + file);
            }
            changelog = new Yaml().load(stream);
        }
        for (Map<String, Object> entry : (List<Map<String, Object>>) changelog.get("databaseChangeLog")) {
            Map<String, Object> include = (Map<String, Object>) entry.get("include");
            if (include != null) {
                String target = (String) include.get("file");
                if (Boolean.TRUE.equals(include.get("relativeToChangelogFile"))) {
                    target = Path.of(file).resolveSibling(target).normalize().toString().replace('\\', '/');
                }
                if (Boolean.FALSE.equals(include.get("errorIfMissing"))
                        && ChangelogTree.class.getClassLoader().getResource(target) == null) {
                    continue;
                }
                expand(target, result);
            } else {
                Map<String, Object> changeSet = (Map<String, Object>) entry.get("changeSet");
                if (changeSet == null) {
                    continue; // for example a property entry of a version changelog
                }
                result.add(file + "|" + changeSet.get("id"));
            }
        }
    }
}
