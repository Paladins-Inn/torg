Feature: Listing briefings
  As a user of the system
  I want to list the briefings I may see
  So that I can find mission preparation information

  Scenario: Listing permitted briefings
    Given a user is logged in
    And the user commands some missions or is an orga, judge, or admin
    When the user requests the briefing list
    Then the list contains active briefings for missions the user commands
    And an orga, judge, or admin sees all active briefings
    And each entry contains permitted briefing data
    And management actions appear only for the mission's commander or an orga, judge, or admin

  Scenario: Listing deleted briefings
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user requests the briefing list including deleted entries
    Then the list includes permitted active and deleted briefings

  Scenario: Viewing briefing tiles
    Given a user is logged in
    And the user commands some missions or is an orga, judge, or admin
    When the user requests the briefing tile page
    Then the page shows tiles instead of a list
    And the tiles show active briefings for missions the user commands
    And an orga, judge, or admin sees tiles for all active briefings
    And each tile contains permitted briefing data
    And management actions appear only for the mission's commander or an orga, judge, or admin

  Scenario: Listing non-public briefings without permission
    Given a user is logged in
    And the user is not a commander, orga, judge, or admin
    When the user requests a list or tile page of non-public briefings
    Then access is denied and no briefing data is shown
