Feature: Creating a note to operatives
  As an orga or admin
  I want to publish a note to operatives
  So that handlers and commanders can investigate informal hooks in the world's history

  Scenario: Creating a note successfully
    Given a user is logged in
    And the user is an orga or admin
    And the note has a valid title and rumour content
    When the user creates the note without selecting an individual operative
    Then the note is saved with its publish date and an internal note
    And the user is led to the detail page of the note
    And it is visible to orga, judge, and admin users at once
    And it is visible from the publish date to handlers with an active operative of one of its factions and to every commander
    And the note is not addressed to a specific operative

  Scenario: Creating a note without permission
    Given a user is logged in
    And the user is not an orga or admin
    When the user attempts to open the form to create a note or to create a note
    Then the user receives the page "Access denied" and no note is created

  Scenario: Creating a note anonymously
    Given a user is not logged in
    When the user attempts to create a note
    Then the user is led to the home page with the notice that a login is needed
    And no note is created

  Scenario: Creating a note with invalid data
    Given a user is logged in
    And the user is an orga or admin
    When the user submits invalid note data
    Then the form shows the errors and keeps the input, and no note is created

  Scenario: Creating a note when the system fails
    Given a user is logged in
    And the user is an orga or admin
    When the user creates the note and the operation fails
    Then the user receives an error message and no partial note is saved

  Scenario Outline: Creating a note with explicit faction assignments as an orga or admin
    Given a user is logged in as <role>
    And the note data is valid and no individual operative is selected
    And factions alpha and bravo exist
    When the user creates a note with the following explicit faction assignments:
      | faction |
      | alpha   |
      | bravo   |
    Then the note is saved with exactly those faction assignments
    And the note is visible from the publish date only to handlers with an active operative of those factions and to commanders

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Creating a note with explicit faction assignments without orga or admin permission
    Given a user is logged in as a judge and is neither an orga nor an admin
    When the user creates a note with the following explicit faction assignments:
      | faction |
      | alpha   |
      | bravo   |
    Then access is denied and no note or explicit faction assignments are created

  Scenario: Entering the publish date and the start of a note as dates
    Given a user is logged in as an orga
    When the user creates a note to operatives with a publish date and a start
    Then both fields are date fields without time
    And the note is published and starts at 00:00 of these days in the time zone of the user
