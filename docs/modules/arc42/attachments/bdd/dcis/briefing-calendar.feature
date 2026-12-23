Feature: Viewing the briefing calendar
  As a user of the system
  I want to view scheduled briefings in a calendar
  So that I can plan my participation

  Scenario: Viewing scheduled briefings
    Given a user is logged in
    And the user commands some missions or is an orga, judge, or admin
    When the user opens the briefing calendar for a date range
    Then the calendar shows active briefings for missions the user commands within that range
    And an orga, judge, or admin sees all active briefings scheduled within that range
    And each calendar entry contains permitted briefing data
    And deleted briefings are excluded

  Scenario: Opening a briefing from the calendar
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    And the user is viewing the mission's briefing in the calendar
    When the user selects the briefing
    Then the permitted briefing detail page is shown

  Scenario: Viewing a period without briefings
    Given no permitted active briefings are scheduled in the selected date range
    When the user opens the briefing calendar for that range
    Then the calendar shows that no briefings are scheduled

  Scenario: Viewing non-public briefings in the calendar without permission
    Given a user is logged in
    And the user is not a commander, orga, judge, or admin
    When the user opens the calendar of non-public briefings
    Then access is denied and no briefing data is shown

  Scenario: Loading the calendar when the system fails
    Given a user is logged in
    And the user commands some missions or is an orga, judge, or admin
    When the user opens the calendar and loading fails
    Then the user receives an error message rather than an empty calendar

  Scenario: Switching between the list and the calendar
    Given a user is viewing a list of briefings
    When the user chooses the calendar in the title bar
    Then the calendar of the current month shows the same briefings
    And the same switch leads back to the list
    And this holds for the briefing list, the tab Briefings of a mission, the tab Missions of a commander, the personnel file of an operative, and the home page
    And the calendar of a personnel file shows briefings only
