Feature: Deleting an internal note for an operative
  As an orga or admin
  I want to delete an internal note
  So that it is no longer active

  Scenario: Deleting an internal note successfully
    Given a user is logged in
    And the user is an orga or admin
    And the note belongs to an operative in the selected faction
    When the user deletes the note
    Then the note is marked as deleted and excluded from the active note list
    And the operative remains unchanged

  Scenario: Deleting an internal note without permission
    Given a user is logged in
    And the user is not an orga or admin
    When the user attempts to delete the note
    Then access is denied and the note remains unchanged

  Scenario: Deleting an internal note that does not exist
    Given a user is logged in
    And the user is an orga or admin
    When the user deletes a note that does not exist
    Then the system behaves as if the operation succeeded

  Scenario: Deleting an internal note when the system fails
    Given a user is logged in
    And the user is an orga or admin
    When the user deletes the note and the operation fails
    Then the user receives an error message and the note remains unchanged
