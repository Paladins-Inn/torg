Feature: Viewing a report
  As a report owner, mission operator, orga, judge, or admin
  I want to view a report
  So that I can review an unplanned mission's outcome

  Scenario: Viewing a report successfully
    Given a user is logged in
    And the user owns the report, was an operator in its mission, or is an orga, judge, or admin
    When the user opens the report detail page
    Then the page shows the permitted report data
    And edit actions appear only for the report's owner or an orga, judge, or admin

  Scenario: Viewing a non-public report without permission
    Given a user is logged in
    And the user does not own the report, was not an operator in its mission, and is not an orga, judge, or admin
    And the report is not marked as publicly visible
    When the user opens the report detail page
    Then access is denied and no report data is shown

  Scenario: Viewing a report that does not exist
    Given a user is logged in
    When the user opens a report that does not exist
    Then the user receives a not-found message

  Scenario: Viewing a deleted report as a commander
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the report is deleted
    When the user opens the report detail page
    Then the user receives a not-found message and no report data is shown
