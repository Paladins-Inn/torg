/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.drmfixtures.violating;

import de.paladinsinn.torg.codex.data.repository.SpellRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Violates A1: a new REST controller reading a catalog repository directly. */
@TestComponent
@RestController
@RequestMapping("/fixtures/spells")
@RequiredArgsConstructor
public class NewCatalogRestController {

    private final SpellRepository repository;

    @GetMapping
    public List<String> names() {
        return repository.findAll().stream().map(spell -> spell.getName()).toList();
    }
}
