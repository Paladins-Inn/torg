Feature: Creating an internal note for an operative
  As an orga or admin
  I want to create an internal note for an operative
  So that authorised organisers can record information about the operative

  Scenario: Creating an internal note successfully
    Given a user is logged in
    And the user is an orga or admin
    And the operative exists in the selected faction
    And the note data is valid
    When the user creates the note for the operative
    Then the note is saved and linked to the operative
    And the note is visible only to orga and admins

  Scenario: Creating an internal note without permission
    Given a user is logged in
    And the user is not an orga or admin
    When the user attempts to create a note for an operative
    Then access is denied and no note is created

  Scenario: Creating a note for an operative outside the selected faction
    Given a user is logged in
    And the user is an orga or admin
    And the operative belongs to another faction
    When the user creates a note for the operative through the selected faction
    Then the user receives a not-found message and no note is created

  Scenario: Creating an internal note with invalid data
    Given a user is logged in
    And the user is an orga or admin
    When the user submits invalid note data
    Then the user receives validation errors and no note is created

  Scenario: Creating an internal note when the system fails
    Given a user is logged in
    And the user is an orga or admin
    When the user creates the note and the operation fails
    Then the user receives an error message and no partial note is saved
