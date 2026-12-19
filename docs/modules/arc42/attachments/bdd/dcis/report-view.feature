Feature: Viewing a report
  As a report owner, judge, or admin
  I want to view a report
  So that I can review an unplanned mission's outcome

  Scenario: Viewing a report successfully
    Given a user is logged in
    And the user owns the report or is a judge or admin
    When the user opens the report detail page
    Then the page shows the report data and edit actions

  Scenario: Viewing a non-public report without permission
    Given a user is logged in
    And the user does not own the report and is not a judge or admin
    And the report is not marked as publicly visible
    When the user opens the report detail page
    Then access is denied and no report data is shown

  Scenario: Viewing a report that does not exist
    Given a user is logged in
    And the user is a judge or admin
    When the user opens a report that does not exist
    Then the user receives a not-found message
