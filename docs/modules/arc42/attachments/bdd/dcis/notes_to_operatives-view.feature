Feature: Viewing an internal note for an operative
  As an orga or admin
  I want to view an operative's internal note
  So that I can read the recorded information

  Scenario: Viewing an internal note successfully
    Given a user is logged in
    And the user is an orga or admin
    And the note belongs to an operative in the selected faction
    When the user opens the note detail page
    Then the page shows the internal note and permitted edit actions

  Scenario: Viewing an internal note as the operative's handler
    Given a user is logged in
    And the user is the operative's handler
    And the user is not an orga or admin
    When the user opens the note detail page
    Then access is denied and no internal note data is shown

  Scenario: Viewing an internal note anonymously
    Given a user is not logged in
    When the user opens the note detail page
    Then access is denied and no internal note data is shown

  Scenario: Viewing a missing note or a note outside the selected faction
    Given a user is logged in
    And the user is an orga or admin
    And the note does not exist in the selected faction
    When the user opens the note detail page
    Then the user receives a not-found message and no note data is shown
