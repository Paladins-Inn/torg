Feature: Listing reports
  As a user of the system
  I want to list the reports I may see
  So that I can review unplanned campaign operations

  Scenario: Listing permitted reports
    Given a user is logged in
    And the user owns some reports, was an operator in the reported missions, or is an orga, judge, or admin
    When the user requests the report list
    Then the list contains active reports the user owns or whose missions they participated in as an operator
    And an orga, judge, or admin sees all active reports
    And each entry contains permitted report data
    And management actions appear only for the report's owner or an orga, judge, or admin

  Scenario: Listing deleted reports
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user requests the report list including deleted entries
    Then the list includes permitted active and deleted reports

  Scenario: Viewing report tiles
    Given a user is logged in
    And the user owns some reports, was an operator in the reported missions, or is an orga, judge, or admin
    When the user requests the report tile page
    Then the page shows tiles instead of a list
    And the tiles show active reports the user owns or whose missions they participated in as an operator
    And an orga, judge, or admin sees tiles for all active reports
    And each tile contains permitted report data
    And management actions appear only for the report's owner or an orga, judge, or admin

  Scenario: Listing non-public reports without permission
    Given a user is logged in
    And the user owns no reports, was not an operator in the reported missions, and is not an orga, judge, or admin
    When the user requests a list or tile page of other users' non-public reports
    Then access is denied and no report data is shown
