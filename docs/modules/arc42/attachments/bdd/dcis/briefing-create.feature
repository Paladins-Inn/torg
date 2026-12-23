Feature: Creating a briefing
  As a mission commander, orga, judge, or admin
  I want to create a briefing
  So that participants can prepare for a mission

  Scenario: Creating a briefing successfully
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    And the briefing data is valid and refers to an existing mission
    And exactly one existing faction assigned to the mission is selected
    When the user creates the briefing
    Then the briefing is saved for that mission
    And the briefing belongs to the selected faction

  Scenario: Creating a briefing without permission
    Given a user is logged in
    And the user is not the commander of the mission, an orga, a judge, or an admin
    When the user attempts to create a briefing
    Then access is denied and no briefing is created

  Scenario: Creating a briefing with invalid data
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user submits invalid briefing data
    Then the user receives validation errors and no briefing is created

  Scenario: Creating a briefing when the system fails
    Given a user is logged in
    And the user is the commander of the mission or is an orga, judge, or admin
    When the user creates the briefing and the operation fails
    Then the user receives an error message and no partial briefing is saved

  Scenario Outline: Choosing the faction for a briefing of a multi-faction mission
    Given a user is logged in as the commander of the mission
    And the mission has the following assigned factions:
      | faction |
      | alpha   |
      | bravo   |
    When the user creates a briefing and explicitly selects faction <faction>
    Then the briefing is saved for exactly faction <faction>
    And the briefing does not inherit all of the mission's faction assignments

    Examples:
      | faction |
      | alpha   |
      | bravo   |

  Scenario Outline: Creating a briefing with an invalid faction selection
    Given a user is logged in as the commander of the mission
    And the mission has the following assigned factions:
      | faction |
      | alpha   |
      | bravo   |
    When the user creates a briefing with <selection>
    Then the user receives a faction-validation error and no briefing is created
    And no faction is selected automatically

    Examples:
      | selection                           |
      | no faction                          |
      | more than one faction               |
      | a faction that does not exist       |
      | an existing faction not in the list |

  Scenario: Choosing only missions that have not ended at the date of the briefing
    Given a user is logged in
    And the user is a commander
    And the faction has a mission that ends before the date of the briefing and one that ends after it
    When the user enters the date of the briefing
    Then the mission choice offers only the missions that have not ended at that date
    And a chosen mission stays chosen if it is still offered
    And without a date the mission choice offers the missions that have not ended today

  Scenario: Creating a briefing of a mission that has ended at its date
    Given a user is logged in
    And the user is a commander
    When the user creates a briefing of a mission that has ended at the date of the briefing
    Then the user receives a validation error that the mission has ended and no briefing is created

  Scenario: Creating a briefing with the default places
    Given a user is logged in
    And the user is a commander
    When the user creates a briefing and leaves the places unchanged
    Then the briefing seeks 5 operatives
    And the briefing has 0 reserved places

  Scenario Outline: Creating a briefing with places outside the allowed range
    Given a user is logged in
    And the user is a commander
    When the user creates a briefing that seeks <operatives> operatives and reserves <reserved> places
    Then the user receives a validation error at the invalid field and no briefing is created

    Examples:
      | operatives | reserved |
      | 0          | 0        |
      | 100        | 0        |
      | 4          | 5        |
      | 4          | -1       |
