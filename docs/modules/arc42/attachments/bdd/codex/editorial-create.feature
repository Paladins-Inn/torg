Feature: Create a catalog record
  As an editor
  I want to create a record of an authorised publication
  So that the catalog grows

  Scenario: Creating a valid record
    Given An editor holds publication:write for every assigned publication
    And The data is valid
    When The editor saves the new record
    Then The record is created

  Scenario: Creating with a missing permission
    Given A record names a publication the editor may not write
    When The editor saves it
    Then The save is denied with status 403

  Scenario: Creating invalid data
    Given The data violates a rule
    When The editor saves it
    Then The form is shown again with a diagnostic under the field
