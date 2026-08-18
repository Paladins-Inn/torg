/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex;

import org.springframework.boot.SpringApplication;

public class TestTorgCodexApplication {
  
  static void main(String[] args) {
    SpringApplication.from(TorgCodexApplication::main).with(TestcontainersConfiguration.class)
                     .run(args)
    ;
  }
  
}
