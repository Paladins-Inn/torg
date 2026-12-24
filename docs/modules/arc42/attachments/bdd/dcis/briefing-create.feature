Feature: Creating a briefing
  As a commander, orga, judge, or admin
  I want to create a briefing
  So that participants can prepare for a mission

  Scenario: Creating a briefing successfully
    Given a user is logged in with a user profile
    And the user is a commander, orga, judge, or admin
    And the briefing data is valid and refers to an existing mission that the user may see
    And exactly one existing faction assigned to the mission is selected
    When the user creates the briefing
    Then the briefing is saved for that mission
    And the briefing belongs to the selected faction
    And the user becomes the commander of the briefing

  Scenario: Creating a briefing without permission
    Given a user is logged in
    And the user is not a commander, an orga, a judge, or an admin
    When the user opens or submits the form for a new briefing
    Then access is denied and no briefing is created
    And the briefing list shows the user no create button

  Scenario: Creating a briefing with invalid data
    Given a user is logged in
    And the user is a commander, orga, judge, or admin
    When the user submits invalid briefing data
    Then the form shows the validation errors and no briefing is created

  Scenario: Creating a briefing when the system fails
    Given a user is logged in
    And the user is a commander, orga, judge, or admin
    When the user creates the briefing and the operation fails
    Then the user receives an error message and no partial briefing is saved

  Scenario Outline: Choosing the faction for a briefing of a multi-faction mission
    Given a user is logged in as a commander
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
    Given a user is logged in as a commander
    And the mission has the following assigned factions:
      | faction |
      | alpha   |
      | bravo   |
    When the user creates a briefing with <selection>
    Then the user receives a faction-validation error and no briefing is created
    And the DCIS does not fill in a missing faction

    Examples:
      | selection                           |
      | no faction                          |
      | more than one faction               |
      | a faction that does not exist       |
      | an existing faction not in the list |

  Scenario: Choosing only missions that have not ended at the date of the briefing
    Given a user is logged in
    And the user is a commander
    And the faction selected in the sidebar has a mission that ends before the date of the briefing and one that ends after it
    When the user enters the date of the briefing
    Then the mission choice offers only the missions of that faction that have not ended at that date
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

  Scenario: Preselecting the faction of a new briefing
    Given a user is logged in as a commander
    When the user opens the form for a new briefing
    Then the faction field shows the faction selected in the sidebar
    And the field offers every faction, but only a faction of the mission passes the validation

  Scenario: Entering the date and time of a new briefing
    Given a user is logged in as a commander
    When the user opens the form for a new briefing
    Then the form offers a date field, an hour select from 00 to 23, a minute select from 00 to 55 in steps of five minutes, and a searchable time zone select
    And the time zone select shows the time zone of the user
    And all of them work without JavaScript

  Scenario: Saving the date of a briefing in UTC with the time zone of the commander
    Given a user is logged in as a commander
    When the user creates a briefing on 28 March 2027 at 19:05 in the time zone America/New_York
    Then the briefing stores the date 2027-03-28T23:05:00Z
    And the briefing stores the time zone America/New_York of the commander

  Scenario Outline: Creating a briefing with a minute outside the raster or an unknown time zone
    Given a user is logged in as a commander
    When the user submits a briefing with the minute <minute> and the time zone <zone>
    Then the form shows the errors of all invalid date and time fields at once and no briefing is created

    Examples:
      | minute | zone          |
      | 07     | Europe/Berlin |
      | 05     | Mars/Base     |
