Feature: Listing reports
  As a user of the system
  I want to list the reports I may see
  So that I can review unplanned campaign operations

  Scenario: Listing permitted reports
    Given a user is logged in
    And the user owns some reports or is a judge or admin
    When the user requests the report list
    Then the list contains the user's active reports
    And a judge or admin sees all active reports
    And each entry contains permitted report data
    And management actions appear only for the report's owner or a judge or admin

  Scenario: Listing deleted reports
    Given a user is logged in
    And the user is a judge or admin
    When the user requests the report list including deleted entries
    Then the list includes permitted active and deleted reports

  Scenario: Viewing report tiles
    Given a user is logged in
    And the user owns some reports or is a judge or admin
    When the user requests the report tile page
    Then the page shows tiles instead of a list
    And the tiles show the user's active reports
    And a judge or admin sees tiles for all active reports
    And each tile contains permitted report data
    And management actions appear only for the report's owner or a judge or admin

  Scenario: Listing non-public reports without permission
    Given a user is logged in
    And the user does not own any reports and is not a judge or admin
    When the user requests a list or tile page of other users' non-public reports
    Then access is denied and no report data is shown
