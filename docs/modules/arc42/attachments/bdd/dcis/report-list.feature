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

  Scenario: Listing deleted reports as an orga, judge, or admin
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user requests the report list including deleted entries
    Then the list includes active and deleted reports with all permitted data
    And each deleted entry offers a detail page and a restoration action

  Scenario: Listing deleted reports as a commander
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the user is the commander of reports that are deleted
    When the user requests the report list including deleted entries
    Then the list includes those deleted reports in a narrow view
    And each entry shows only the name or mission, date, location, status, and the deleted marker
    And no team, no debrief texts, and no note to operatives details are shown
    And each entry offers a restoration action but no detail page

  Scenario: Listing deleted reports as another user
    Given a user is logged in or not logged in
    And the user is neither an orga, a judge, an admin, nor a commander with deleted reports of their own
    When the user requests the report list including deleted entries
    Then no deleted report is listed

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
