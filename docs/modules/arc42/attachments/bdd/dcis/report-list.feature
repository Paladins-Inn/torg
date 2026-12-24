Feature: Listing reports
  As a user of the system
  I want to list the reports I may see
  So that I can review unplanned campaign operations

  Scenario: Listing permitted reports
    Given a user is logged in
    And the user commands some reports, handles an operative with a confirmed registration for a report, or is an orga, judge, or admin
    When the user requests the report list
    Then the list contains the active reports of the faction selected in the sidebar that the user commands
    And it contains the active reports in which an operative of the user has a confirmed registration
    And an orga, judge, or admin sees all active reports
    And each entry contains permitted report data
    And the user may filter the list by the first and the last day

  Scenario: Filtering reports by commander as an orga, judge, or admin
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user requests the report list for one commander
    Then the list contains only the reports of that commander
    And the filter accepts only a user profile that the user may see; any other one is rejected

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
    And each entry shows only the name, date, faction, success state, and the deleted marker
    And no team, no debrief texts, and no note to operatives details are shown
    And each entry offers a restoration action
    And following the entry loads no detail page but shows the toast that the page does not exist

  Scenario: Listing deleted reports as another user
    Given a user is logged in
    And the user is neither an orga, a judge, an admin, nor a commander with deleted reports of their own
    When the user requests the report list including deleted entries
    Then no deleted report is listed

  Scenario: Viewing the report list as tiles
    Given a user is logged in
    When the user requests the report list
    Then the list shows each report that the user may see as a tile, with its title image if it has one
    And each tile links to the detail page of the report
    And no tile offers an edit action
    And the edit actions are on the detail page, for the commander of the report or an orga, judge, or admin only

  Scenario: Listing non-public reports without permission
    Given a user is logged in
    And the user commands no reports, handles no operative with a confirmed registration for a report, and is not an orga, judge, or admin
    When the user requests the report list
    Then the list is empty
    And the user sees no report of other users

  Scenario: Listing reports anonymously
    Given a user is not logged in
    When the user requests the report list
    Then the user is led to the home page with the notification that a login is needed

  Scenario: Filtering reports by days in the time zone of the user
    Given a user filters the reports from one day to another day
    Then the filter starts at 00:00 of the first day and ends at 23:59:59 of the last day in the time zone of the user
