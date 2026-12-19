Feature: Transferring an operative between factions
  As the handler of an operative
  I want to transfer my operative to another faction
  So that the operative can participate in the new faction's activities

  Scenario: Transferring an operative successfully
    Given a user is logged in as the handler of an operative
    And the operative belongs to one faction
    And the target faction exists and differs from the current faction
    When the user transfers the operative to the target faction
    Then the operative belongs only to the target faction

  Scenario: Transferring another handler's operative without permission
    Given a user is logged in
    And the user is not the handler of the operative
    When the user attempts to transfer the operative
    Then access is denied and the operative remains unchanged

  Scenario: Transferring an operative to an unknown faction
    Given a user is logged in as the handler of an operative
    When the user selects a target faction that does not exist
    Then the user receives a not-found message and the operative's faction remains unchanged

  Scenario: Transferring an operative with approved briefing registrations
    Given a user is logged in as the handler of an operative
    And factions alpha, bravo, and charlie exist
    And the operative belongs to faction alpha
    And the operative has the following briefing registrations:
      | briefing | faction | state     |
      | first    | alpha   | approved  |
      | second   | bravo   | approved  |
      | third    | alpha   | tentative |
    When the user transfers the operative to faction charlie
    Then the operative has the following briefing registrations:
      | briefing | faction | state     |
      | first    | alpha   | tentative |
      | second   | bravo   | tentative |
      | third    | alpha   | tentative |
    And each briefing's commander must approve that registration again
    And the briefings' assigned factions remain unchanged

  Scenario: Transferring an operative when the system fails
    Given a user is logged in as the handler of an operative
    And the operative has approved briefing registrations
    When the user transfers the operative and the operation fails
    Then the user receives an error message
    And the operative's faction and all registration states remain unchanged
