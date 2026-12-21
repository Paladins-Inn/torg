Feature: Update a catalog record
  As an editor
  I want to change an authorised record
  So that errors are corrected and content stays current

  Scenario: Updating a valid record
    Given An authorised record exists
    When The editor saves valid changes
    Then The record is updated

  Scenario: Updating with a permission gap
    Given A proposed change adds a publication the editor may not write
    When The editor saves it
    Then The save is denied

  Scenario: Updating invalid data
    Given The change violates a rule
    When The editor saves it
    Then The form shows the diagnostic and nothing is saved
