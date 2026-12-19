Feature: Editing an internal note for an operative
  As an orga or admin
  I want to edit an internal note
  So that the recorded information stays current

  Scenario: Editing an internal note successfully
    Given a user is logged in
    And the user is an orga or admin
    And the note belongs to an operative in the selected faction
    When the user saves valid changes to the note
    Then the changes are saved and remain visible only to orga and admins

  Scenario: Editing an internal note without permission
    Given a user is logged in
    And the user is not an orga or admin
    When the user attempts to edit the note
    Then access is denied and the note remains unchanged

  Scenario: Saving an internal note changed by another user
    Given a user is logged in
    And the user is an orga or admin
    And the saved note has changed since the user opened it
    When the user saves their changes
    Then the user receives a conflict notification showing the intervening changes
    And no changes are overwritten without the user's confirmation

  Scenario: Editing an internal note when the system fails
    Given a user is logged in
    And the user is an orga or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the note remains unchanged
