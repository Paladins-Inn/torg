Feature: List and search records in the editorial scope
  As an editor
  I want to browse and search the records I may edit
  So that I find the record to work on

  Scenario: Listing records of the scope
    Given An editor holds the permissions of some publications
    When The editor opens an area
    Then Only records covered by the permissions are listed

  Scenario: Searching
    Given An editor opens an area
    When The editor searches for a part of a name
    Then Matching records of the scope are listed

  Scenario: Opening the editor without sign-in
    Given A user is not signed in
    When The user opens /admin
    Then The user is sent to the editorial sign-in at the identity provider
