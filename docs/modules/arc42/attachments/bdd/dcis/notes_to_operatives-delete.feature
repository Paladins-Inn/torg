Feature: Deleting a note to operatives
  As an orga or admin
  I want to delete a public campaign rumour
  So that it is no longer available as an active notice

  Scenario: Deleting a note successfully
    Given a user is logged in
    And the user is an orga or admin
    And the note is an active public campaign document
    When the user deletes the note
    Then the note is marked as deleted and excluded from the active note list
    And its rumour content and faction assignments are retained for restoration

  Scenario: Deleting a note without permission
    Given a user is logged in
    And the user is not an orga or admin
    When the user attempts to delete the note
    Then access is denied and the note remains unchanged

  Scenario: Deleting a note that does not exist
    Given a user is logged in
    And the user is an orga or admin
    When the user deletes a note that does not exist
    Then the system behaves as if the operation succeeded

  Scenario: Deleting a note when the system fails
    Given a user is logged in
    And the user is an orga or admin
    When the user deletes the note and the operation fails
    Then the user receives an error message and the note remains unchanged

  Scenario: Deleting a note anonymously
    Given a user is not logged in
    When the user attempts to delete a public note
    Then authentication is required and the note remains active
