Feature: Listing arbitrations
  As a user of the system
  I want to list the arbitrations I may see
  So that I can follow their handling

  Scenario: Listing arbitrations as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user requests the arbitration list
    Then the list contains all active arbitrations

  Scenario: Listing deleted arbitrations
    Given a user is logged in
    And the user is a judge or admin
    When the user requests the arbitration list including deleted entries
    Then the list includes permitted active and deleted arbitrations

  Scenario: Listing arbitrations as a user
    Given a user is logged in
    And the user is not a judge or admin
    And the user is part of some arbitrations or started them
    When the user requests the arbitration list
    Then the list contains all active arbitrations the user is part of or started

  Scenario: Viewing arbitration tiles as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user requests the arbitration tile page
    Then the page shows tiles instead of a list
    And a tile shows the permitted data for each active arbitration

  Scenario: Viewing deleted arbitration tiles
    Given a user is logged in
    And the user is a judge or admin
    When the user requests the arbitration tile page including deleted entries
    Then the page shows tiles instead of a list
    And the tiles include permitted active and deleted arbitrations

  Scenario: Viewing arbitration tiles as a user
    Given a user is logged in
    And the user is not a judge or admin
    And the user is part of some arbitrations or started them
    When the user requests the arbitration tile page
    Then the page shows tiles instead of a list
    And a tile shows the permitted data for each active arbitration the user is part of or started
    And the page does not show other arbitrations
