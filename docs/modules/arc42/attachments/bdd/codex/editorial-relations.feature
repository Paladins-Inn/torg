Feature: Maintain relationships and assign tags
  As an editor
  I want to link records and assign tags
  So that readers can navigate between related entries

  Scenario: Linking records
    Given The editor may read both endpoints
    When The editor adds a relationship
    Then It is saved with the record

  Scenario: Linking an unreadable record
    Given The editor may not read an endpoint
    When The editor adds the relationship
    Then The save is denied

  Scenario: Creating a missing tag while saving
    Given An entry carries a tag that does not exist
    When The editor saves the entry
    Then The tag is created and assigned
