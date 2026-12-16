/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import de.paladinsinn.torg.codex.domain.model.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TagPathsTest {
    private static Tag tag(UUID id, String name, UUID parent) {
        return new Tag(id, name, null, parent, null);
    }

    @Test
    void pathsRunFromTheRootToTheTag() {
        UUID magic = UUID.randomUUID();
        UUID fire = UUID.randomUUID();
        UUID root = UUID.randomUUID();
        var paths = TagPaths.paths(List.of(tag(fire, "Fire", magic), tag(magic, "Magic", null), tag(root, "Gear", null)));

        assertThat(paths).containsEntry(fire, "Magic › Fire").containsEntry(magic, "Magic").containsEntry(root, "Gear");
        assertThat(paths.keySet()).containsExactly(fire, magic, root);
    }

    @Test
    void unknownParentsEndThePathAndCyclesAreCut() {
        UUID orphan = UUID.randomUUID();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        var paths = TagPaths.paths(List.of(tag(orphan, "Orphan", UUID.randomUUID()), tag(a, "A", b), tag(b, "B", a)));

        assertThat(paths).containsEntry(orphan, "Orphan").containsEntry(a, "B › A").containsEntry(b, "A › B");
    }

    @Test
    void deepPathsAreLimited() {
        List<Tag> chain = new ArrayList<>();
        UUID parent = null;
        for (int i = 0; i < TagPaths.MAX_DEPTH + 2; i++) {
            UUID id = UUID.randomUUID();
            chain.add(tag(id, "T" + i, parent));
            parent = id;
        }
        String deepest = TagPaths.paths(chain).get(parent);

        assertThat(deepest.split(TagPaths.SEPARATOR)).hasSize(TagPaths.MAX_DEPTH).endsWith("T" + (TagPaths.MAX_DEPTH + 1));
    }
}
