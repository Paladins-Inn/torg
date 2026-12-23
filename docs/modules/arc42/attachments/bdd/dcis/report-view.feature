Feature: Viewing a report
  As the commander of a report, a handler of an operative in it, an orga, a judge, or an admin
  I want to view a report
  So that I can review an unplanned mission's outcome

  Scenario: Viewing a report successfully
    Given a user is logged in
    And the user is the commander of the report, handles an operative with a confirmed registration for it, or is an orga, judge, or admin
    When the user opens the report detail page
    Then the page shows the permitted report data, its team, and its history
    And edit actions appear only for the commander of the report or an orga, judge, or admin

  Scenario: Viewing a non-public report without permission
    Given a user is logged in
    And the user is not the commander of the report, an orga, a judge, or an admin
    And the user handles no operative with a confirmed registration for the report
    And the user has no active operative
    When the user opens the report detail page
    Then the user is led to the home page with the notification that the page does not exist
    And no report data is shown

  Scenario: Registering for a report without reading it
    Given a user is logged in
    And the user handles an active operative but none with a confirmed registration for the report
    And the user is not the commander of the report, an orga, a judge, or an admin
    When the user opens the report detail page
    Then the page shows only the name, faction, and date of the report
    And it shows no team, no debriefs, no note to operatives, no history, and no edit actions
    And the user can register or unregister the own operatives for the report

  Scenario: Viewing a report that does not exist
    Given a user is logged in
    When the user opens a report that does not exist
    Then the user is led to the home page with the notification that the page does not exist

  Scenario: Viewing a deleted report as a commander
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the report is deleted
    When the user opens the report detail page
    Then the user is led to the home page with the notification that the page does not exist
    And no report data is shown

  Scenario: Viewing a report anonymously
    Given a user is not logged in
    When the user opens the report detail page
    Then the user is led to the home page with the notification that a login is needed
