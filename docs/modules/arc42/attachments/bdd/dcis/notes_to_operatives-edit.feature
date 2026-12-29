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
    When the user attempts to open the edit page of the note or to save it
    Then the user receives the page "Access denied", or the notice that the page does not exist if the user may not see the note
    And the note remains unchanged

  Scenario: Saving a note changed by another user
    Given a user is logged in
    And the user is an orga or admin
    And the saved note has changed since the user opened it
    When the user saves their changes
    Then the last save wins, but a faction that the other user removed does not come back
    And a note with another publish date than the form showed remains unchanged
    And the form then shows a conflict message, and the user opens the note again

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
    Then the user is led to the home page with the notice that a login is needed
    And the note remains unchanged

  Scenario: Editing the dates of a note in the time zone of the user
    Given a note to operatives
    When an orga opens the form to edit the note
    Then the publish date and the start show the days in the time zone of the user
