Feature: Undeleting a note to operatives
  As an orga or admin
  I want to restore a deleted campaign rumour
  So that the public can read the notice again

  Scenario: Undeleting a note successfully
    Given a user is logged in
    And the user is an orga or admin
    And the public campaign note is deleted
    When the user undeletes the note
    Then the note is active again and readable by anonymous and all logged-in users
    And its rumour content and faction assignments remain intact

  Scenario: Undeleting a note without permission
    Given a user is logged in
    And the user is not an orga or admin
    When the user attempts to undelete the note
    Then access is denied and the note remains unchanged

  Scenario: Undeleting a note that does not exist
    Given a user is logged in
    And the user is an orga or admin
    When the user undeletes a note that does not exist
    Then the user receives an error stating that the note does not exist

  Scenario: Undeleting a note when the system fails
    Given a user is logged in
    And the user is an orga or admin
    When the user undeletes the note and the operation fails
    Then the user receives an error message and the note remains deleted

  Scenario: Undeleting a note anonymously
    Given a user is not logged in
    When the user attempts to undelete a note
    Then authentication is required and the note remains deleted
