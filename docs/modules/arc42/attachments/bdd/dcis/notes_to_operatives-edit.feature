Feature: Editing a note to operatives
  As an orga or admin
  I want to edit a note to operatives
  So that its informal world history information stays current

  Scenario: Editing a note successfully
    Given a user is logged in
    And the user is an orga or admin
    And the note exists
    When the user saves valid changes to the note
    Then the changes are saved and the visibility rules remain unchanged

  Scenario: Editing a note without permission
    Given a user is logged in
    And the user is not an orga or admin
    When the user attempts to edit the note
    Then access is denied and the note remains unchanged

  Scenario: Saving a note changed by another user
    Given a user is logged in
    And the user is an orga or admin
    And the saved note has changed since the user opened it
    When the user saves their changes
    Then the user receives a conflict notification showing the intervening changes
    And no changes are overwritten without the user's confirmation

  Scenario: Editing a note when the system fails
    Given a user is logged in
    And the user is an orga or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the note remains unchanged

  Scenario Outline: Changing note faction assignments as an orga or admin
    Given a user is logged in as <role>
    And the note exists
    And factions alpha and bravo exist
    When the user saves valid changes with the following faction assignments:
      | faction |
      | alpha   |
      | bravo   |
    Then the note is saved with exactly those faction assignments
    And the visibility rules of the note remain unchanged

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario Outline: Changing note faction assignments without orga or admin permission
    Given a user is logged in as <role> and is neither an orga nor an admin
    And the note has the following assigned factions:
      | faction |
      | alpha   |
    When the user replaces the note's assigned factions with the following list:
      | faction |
      | bravo   |
    Then access is denied and the note's faction assignments remain unchanged

    Examples:
      | role      |
      | judge     |
      | commander |

  Scenario: Editing a note anonymously
    Given a user is not logged in
    When the user attempts to modify a note
    Then authentication is required and the note remains unchanged
