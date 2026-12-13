/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Deterministic random generator returning a scripted sequence and recording the requested bounds.
 */
final class ScriptedRandom implements RandomGenerator {
    private final Deque<Integer> values;
    private final List<int[]> requestedBounds = new ArrayList<>();

    ScriptedRandom(final Integer... values) {
        this.values = new ArrayDeque<>(List.of(values));
    }

    @Override
    public int nextInt(final int origin, final int bound) {
        requestedBounds.add(new int[] {origin, bound});
        return values.removeFirst();
    }

    @Override
    public long nextLong() {
        throw new UnsupportedOperationException("only nextInt(origin, bound) is scripted");
    }

    List<int[]> requestedBounds() {
        return requestedBounds;
    }
}
