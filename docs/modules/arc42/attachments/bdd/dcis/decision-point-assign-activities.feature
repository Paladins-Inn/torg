Feature: Assigning activities to a decision point by time and faction
  As an orga or admin
  I want the missions, reports, and notes to operatives of a decision point to follow from its time window and factions
  So that nobody has to assign them by hand and the evaluation always uses the current data

  Scenario Outline: Assigning missions by the end of the mission and the faction
    Given a user is logged in with only the <role> role
    And the decision point has the factions alpha and bravo
    And its time window is from 2026-12-01T00:00:00Z to 2026-12-31T00:00:00Z
    And the following missions exist:
      | mission | faction | end                  |
      | first   | alpha   | 2026-12-10T20:00:00Z |
      | second  | bravo   | 2026-12-31T00:00:00Z |
      | third   | alpha   | 2026-12-01T00:00:00Z |
      | fourth  | charlie | 2026-12-10T20:00:00Z |
      | fifth   | alpha   | 2027-01-01T00:00:00Z |
    When the user opens the missions of the decision point
    Then the following missions are assigned:
      | mission |
      | first   |
      | second  |
      | third   |
    And no assignment was saved

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Computing the end of a mission from its start and period
    Given a user is logged in as an orga or admin
    And a mission starts before the time window and its period ends inside the window
    When the user opens the missions of the decision point
    Then the mission is assigned because its end lies in the window
    And all times are compared in UTC

  Scenario: Assigning a multi-faction mission with a matching faction
    Given a user is logged in as an orga or admin
    And the decision point has the faction alpha
    And a mission ends inside the window and has the factions alpha and bravo
    When the user opens the missions of the decision point
    Then the mission is assigned
    And the evaluation counts only the debriefs of briefings of faction alpha

  Scenario: Excluding a mission of another faction
    Given a user is logged in as an orga or admin
    And the decision point has the faction alpha
    And a mission ends inside the window and has only the faction bravo
    When the user opens the missions of the decision point
    Then the mission is not assigned

  Scenario: Excluding deleted objects
    Given a user is logged in as an orga or admin
    And a mission, a report, and a note to operatives fit the window and the factions of the decision point
    And all three are deleted
    When the user opens the assigned objects of the decision point
    Then none of them is assigned

  Scenario: Assigning reports by date and faction
    Given a user is logged in as an orga or admin
    And the decision point has the faction alpha and the time window from day 1 to day 30
    And the following reports exist:
      | report | faction | date   |
      | first  | alpha   | day 1  |
      | second | alpha   | day 30 |
      | third  | alpha   | day 31 |
      | fourth | bravo   | day 15 |
    When the user opens the reports of the decision point
    Then the reports first and second are assigned

  Scenario Outline: Assigning notes to operatives secretly
    Given a user is logged in with only the <role> role
    And a note to operatives ends inside the window and has a faction of the decision point
    When the user opens the notes to operatives of the decision point
    Then the note is assigned
    And the assignment is visible only to orga, admin, and judge users
    And the assignment is absent from the lists, tiles, and details of all other users

    Examples:
      | role  |
      | orga  |
      | admin |
      | judge |

  Scenario: Moving an object by changing its date
    Given a user is logged in as an orga or admin
    And a report is assigned to the decision point
    When the user changes the date of the report to a day outside the window
    Then the report is no longer assigned to the decision point
    And the evaluation shows the new numbers at once

  Scenario: Assigning one object to several decision points
    Given two decision points have overlapping windows and the faction alpha
    And a report of faction alpha has a date in the overlap
    When a user opens the reports of both decision points
    Then the report is assigned to both decision points

  Scenario Outline: Reading the assigned objects without the right to read them
    Given a user is logged in with only the <role> role
    And the decision point is rated
    When the user attempts to open the reports or the notes to operatives of the decision point
    Then access is denied
    And no secret note association is disclosed

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |

  Scenario: Showing only published missions to readers without management rights
    Given a user is logged in with only the handler role
    And the decision point is rated
    And an assigned mission is not published
    When the user opens the missions of the decision point
    Then the unpublished mission is not listed

  Scenario: Reading the assigned objects anonymously
    Given a user is not logged in
    And the decision point is rated
    When the user attempts to open the reports or the notes to operatives of the decision point
    Then authentication is required
    And no secret note association is disclosed

  Scenario: Assigning activities when the system fails
    Given a user is logged in as an orga or admin
    When the user opens the assigned objects and the operation fails
    Then the user receives an error message instead of an empty list
