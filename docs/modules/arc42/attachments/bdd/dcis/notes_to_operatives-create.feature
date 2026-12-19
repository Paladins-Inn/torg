Feature: Creating a note to operatives
  As an orga or admin
  I want to publish a public campaign rumour
  So that readers can investigate informal hooks in the world's history

  Scenario: Creating a public note successfully
    Given a user is logged in
    And the user is an orga or admin
    And the note has a valid title and rumour content
    When the user creates the note without selecting an individual operative
    Then the note is saved as a public campaign document
    And anonymous users and logged-in users of every role can read it
    And the note is not addressed to a specific operative

  Scenario: Creating a note without permission
    Given a user is logged in
    And the user is not an orga or admin
    When the user attempts to create a note
    Then access is denied and no note is created

  Scenario: Creating a note anonymously
    Given a user is not logged in
    When the user attempts to create a note
    Then authentication is required and no note is created

  Scenario: Creating a note with invalid data
    Given a user is logged in
    And the user is an orga or admin
    When the user submits invalid note data
    Then the user receives validation errors and no note is created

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
    And the note is public regardless of the reader's faction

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
