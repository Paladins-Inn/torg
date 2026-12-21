Feature: List entries on Discord
  As a reader
  I want to list the entries of an area in Discord
  So that I find the entry to show

  Scenario: Listing an area
    Given A user runs /codex list with an area
    When The area has accessible entries
    Then Only the user sees the list

  Scenario: Narrowing the list
    Given A user adds subarea, cosm, or search
    When The command runs
    Then The list contains only matching accessible entries
