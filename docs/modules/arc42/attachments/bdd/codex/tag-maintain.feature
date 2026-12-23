Feature: Maintain tag definitions
  As an editor-in-chief
  I want to create, rename, re-parent, and delete tags
  So that the tag tree stays consistent

  Scenario: Creating a tag
    Given An editor-in-chief opens the tags
    When The chief saves a new tag
    Then It can be assigned to entries

  Scenario: Renaming or re-parenting
    Given A tag exists
    When The chief renames or moves it
    Then Entries keep the tag under the new name or place

  Scenario: Deleting a tag
    Given A tag exists
    When The chief deletes it
    Then It is removed from all entries

  Scenario: Renaming as a plain editor
    Given An editor without ROLE_CHIEF_EDITOR
    When The editor opens a tag to rename it
    Then The not-found page is returned with status 404 and nothing changes
