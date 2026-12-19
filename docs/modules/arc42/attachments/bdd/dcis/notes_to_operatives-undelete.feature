Feature: Undeleting an internal note for an operative
  As an orga or admin
  I want to restore a deleted internal note
  So that authorised organisers can use it again

  Scenario: Undeleting an internal note successfully
    Given a user is logged in
    And the user is an orga or admin
    And the deleted note belongs to an operative in the selected faction
    When the user undeletes the note
    Then the note is active again and visible only to orga and admins

  Scenario: Undeleting an internal note without permission
    Given a user is logged in
    And the user is not an orga or admin
    When the user attempts to undelete the note
    Then access is denied and the note remains unchanged

  Scenario: Undeleting an internal note that does not exist
    Given a user is logged in
    And the user is an orga or admin
    When the user undeletes a note that does not exist
    Then the user receives an error stating that the note does not exist

  Scenario: Undeleting an internal note when the system fails
    Given a user is logged in
    And the user is an orga or admin
    When the user undeletes the note and the operation fails
    Then the user receives an error message and the note remains deleted
