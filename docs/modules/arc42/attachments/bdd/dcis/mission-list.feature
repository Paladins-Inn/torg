Feature: Listing missions
  As a user of the system
  I want to list official missions
  So that I can find planned campaign operations

  Scenario: Listing missions anonymously
    Given a user is not logged in
    When the user requests the mission list
    Then the list shows only published active missions
    And each entry contains public data only and no management actions

  Scenario: Listing missions when logged in without a management role
    Given a user is logged in
    And the user is neither an orga, a judge, nor an admin
    When the user requests the mission list
    Then the list contains only published active missions
    And no management actions appear

  Scenario: Listing missions as an orga, judge, or admin
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user requests the mission list
    Then the list contains all active missions, published or not
    And management actions appear

  Scenario: Listing deleted missions
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user requests the mission list including deleted entries
    Then the list includes active and deleted missions, published or not

  Scenario: Viewing mission tiles
    Given a user is logged in
    When the user requests the mission tile page
    Then the page shows tiles instead of a list
    And each tile shows an active mission that the user may see
    And unpublished missions appear only if the user is an orga, judge, or admin
    And management actions appear only if the user is an orga, judge, or admin
