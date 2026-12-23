Feature: Maintain records without publication assignment
  As an editor-in-chief
  I want to maintain records that lack publication assignments
  So that no record is orphaned

  Scenario: Editing an unassigned record
    Given A record has no publication assignment
    When The chief edits it
    Then The change is saved

  Scenario: Editing as a publication editor
    Given An editor holds publication permissions only
    When The editor opens the unassigned record
    Then The not-found page is returned with status 404, as for a missing record
