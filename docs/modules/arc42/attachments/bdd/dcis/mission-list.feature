Feature: Listing missions
  As a user of the system
  I want to list official missions
  So that I can find planned campaign operations

  Scenario: Listing missions anonymously
    Given a user is not logged in
    When the user requests the mission list
    Then the list shows only active missions permitted for public viewing
    And each entry contains public data only and no management actions

  Scenario: Listing missions when logged in
    Given a user is logged in
    When the user requests the mission list
    Then the list contains all active missions
    And management actions appear only if the user is an orga, judge, or admin

  Scenario: Listing deleted missions
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user requests the mission list including deleted entries
    Then the list includes permitted active and deleted missions

  Scenario: Viewing mission tiles
    Given a user is logged in
    When the user requests the mission tile page
    Then the page shows tiles instead of a list
    And each tile contains permitted data for an active mission
    And management actions appear only if the user is an orga, judge, or admin
