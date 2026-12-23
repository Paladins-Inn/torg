Feature: List entries on Discord
  As a reader
  I want to list the entries of an area in Discord
  So that I find the entry to show

  Scenario: Listing an area
    Given A user runs /codex list with an area
    When The area has accessible entries
    Then Only the user sees the list

  Scenario: Narrowing the list
    Given A user adds cosm or search
    When The command runs
    Then The list contains only accessible entries of that cosm or with the text in their names

  Scenario: Listing the members of a list
    Given A user adds subarea with a list of a list area, for example a spell list
    When The command runs
    Then Only the user sees the accessible members of that list

  Scenario: Using subarea or cosm where the area does not support it
    Given A user adds subarea to an area without lists, or cosm to members without cosms
    When The command runs
    Then A hint is shown only to the user
