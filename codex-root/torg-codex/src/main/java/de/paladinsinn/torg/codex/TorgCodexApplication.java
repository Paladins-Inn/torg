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

import java.util.function.IntConsumer;

@SpringBootApplication
@EnableDrivethruRPG
@EnableDrivethruRPGSecurity
@EnableTorgData
public class TorgCodexApplication {

  public static void main(String[] args) {
    launch(args, System::exit);
  }

  /**
   * Runs the operational job selected by {@code --torg.codex.job} and hands its exit code to {@code exit}, or
   * starts the web application when no job is selected.
   *
   * @param args command line arguments
   * @param exit receives the exit code of an operational job
   */
  static void launch(String[] args, IntConsumer exit) {
    if (CommandLineJobRunner.requested(args)) {
      exit.accept(CommandLineJobRunner.run(CommandLineJobRunner.application(), args));
      return;
    }
    SpringApplication.run(TorgCodexApplication.class, args);
  }

}
