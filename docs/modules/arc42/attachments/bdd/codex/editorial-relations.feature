Feature: Maintain relationships and assign tags
  As an editor
  I want to link records and assign tags
  So that readers can navigate between related entries

  Scenario: Linking records
    Given The editor may edit both records
    When The editor adds a relationship
    Then It is saved with the record

  Scenario: Linking a record outside the editorial scope
    Given The editor may not edit a record to link
    When The editor adds the relationship and saves
    Then The save is rejected with status 422 and a diagnostic under the field
    And The diagnostic does not tell whether the record exists
    And Nothing is saved

  Scenario: Creating a missing tag while saving
    Given An entry carries a tag that does not exist
    When The editor saves the entry
    Then The tag is created and assigned
