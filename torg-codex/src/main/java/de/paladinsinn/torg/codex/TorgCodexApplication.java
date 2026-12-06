/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex;

import de.paladinsinn.drivethru.EnableDrivethruRPG;
import de.paladinsinn.security.EnableDrivethruRPGSecurity;
import de.paladinsinn.torg.codex.data.EnableTorgData;
import de.paladinsinn.torg.codex.operations.CommandLineJobRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableDrivethruRPG
@EnableDrivethruRPGSecurity
@EnableTorgData
public class TorgCodexApplication {

  public static void main(String[] args) {
    if (CommandLineJobRunner.requested(args)) {
      System.exit(CommandLineJobRunner.run(CommandLineJobRunner.application(), args));
      return;
    }
    SpringApplication.run(TorgCodexApplication.class, args);
  }

}
