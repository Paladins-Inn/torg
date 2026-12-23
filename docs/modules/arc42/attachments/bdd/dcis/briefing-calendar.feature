Feature: Viewing the briefing calendar
  As a user of the system
  I want to view scheduled briefings in a calendar
  So that I can plan my participation

  Scenario: Viewing scheduled briefings
    Given a user is logged in
    When the user opens the briefing calendar for a month
    Then the calendar shows the active briefings of the faction selected in the sidebar within that month
    And a user without a management role sees the briefings of published missions, the briefings the user commands, and the briefings with a registration of an own operative that is not declined
    And an orga, judge, or admin sees all active briefings scheduled within that month
    And each calendar entry contains permitted briefing data
    And deleted briefings are excluded

  Scenario: Opening a briefing from the calendar
    Given a user is logged in
    And the user is viewing a briefing in the calendar
    When the user selects the briefing
    Then the briefing detail page is shown

  Scenario: Viewing a period without briefings
    Given no permitted active briefings are scheduled in the selected month
    When the user opens the briefing calendar for that month
    Then the calendar shows that no briefings are scheduled

  Scenario: Viewing briefings of unpublished missions in the calendar without permission
    Given a user is logged in
    And the user is not an orga, judge, or admin
    And a briefing belongs to an unpublished mission
    And the user neither commands the briefing nor handles an operative registered for it
    When the user opens the briefing calendar
    Then the calendar does not show that briefing

  Scenario: Viewing the briefing calendar anonymously
    Given a user is not logged in
    When the user opens the briefing calendar
    Then the user is led to the home page with the notification that a login is needed
    And no briefing data is shown

  Scenario: Loading the calendar when the system fails
    Given a user is logged in
    When the user opens the calendar and loading fails
    Then the user receives an error message rather than an empty calendar

  Scenario: Switching between the list and the calendar
    Given a user is viewing a list of briefings
    When the user chooses the calendar in the title bar
    Then the calendar of the current month shows the same briefings
    And the same switch leads back to the list
    And this holds for the briefing list, the tab Briefings of a mission, the tab Missions of a commander, the personnel file of an operative, and the home page
    And the calendar of a personnel file shows briefings only
