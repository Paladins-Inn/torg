Feature: Editing a campaign decision point
  As an orga or admin
  I want to change the data of a decision point
  So that its time window, factions, and world history stay current

  Scenario Outline: Editing an unrated decision point successfully
    Given a user is logged in with only the <role> role
    And the decision point is unrated and factions alpha and bravo exist
    When the user saves valid changes with the following factions:
      | faction |
      | alpha   |
      | bravo   |
    Then the changes and exactly those factions are saved together
    And the decision point remains unrated
    And its history has the entry "Modified decision point"
    And other decision points remain unchanged

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Editing a rated decision point
    Given a user is logged in as an orga or admin
    And the decision point is rated
    When the user saves valid changes to its name, descriptions, long text, image, or time window
    Then the changes are saved
    And the awards and the XP balances of the factions remain unchanged
    And no XP is booked

  Scenario: Changing the factions of a rated decision point
    Given a user is logged in as an orga or admin
    And the decision point is rated
    When the user attempts to change its factions
    Then the user receives an error that the factions of a rated decision point cannot change
    And the factions remain unchanged

  Scenario: Changing the time window moves the assigned objects
    Given a user is logged in as an orga or admin
    And a mission ends inside the time window of the decision point
    And a report of a faction of the point has a date outside the window
    When the user moves the earliest start and the target time so that the mission ends outside and the report date inside
    Then the mission is no longer assigned to the decision point
    And the report is assigned to the decision point
    And no link between the decision point and the objects was saved or has to be changed

  Scenario Outline: Editing a decision point without permission
    Given a user is logged in with only the <role> role
    When the user attempts to modify a decision point
    Then access is denied and the decision point remains unchanged

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |
      | judge     |

  Scenario: Editing a decision point anonymously
    Given a user is not logged in
    When the user attempts to modify a decision point
    Then authentication is required and the decision point remains unchanged

  Scenario Outline: Editing a decision point with invalid data
    Given a user is logged in as an orga or admin
    When the user saves a decision point with <invalid_data>
    Then the user receives validation errors
    And the decision point remains unchanged

    Examples:
      | invalid_data                         |
      | no name                              |
      | a name of more than 100 characters   |
      | no short description                 |
      | a long text of more than 20000 chars |
      | no earliest start                    |
      | no target time                       |
      | a target time not after the start    |
      | no faction                           |
      | an unknown faction                   |

  Scenario: Saving a decision point changed by another user
    Given a user is logged in as an orga or admin
    And the saved decision point has changed since the user opened it
    When the user saves their changes
    Then the user receives a conflict notification
    And no changes are overwritten

  Scenario: Editing a decision point when the system fails
    Given a user is logged in as an orga or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and all saved decision point data remains unchanged
