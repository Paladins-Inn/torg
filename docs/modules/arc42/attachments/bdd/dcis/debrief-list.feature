Feature: Listing debriefs
  As a user of the system
  I want to list the debriefs I may see
  So that I can review mission outcomes

  Scenario: Listing permitted debriefs
    Given a user is logged in
    And the user commands some missions or was operator in it or is an orga, judge, or admin
    When the user requests the debrief list
    Then the list contains active debriefs for missions the user commands
    And an orga, judge, or admin sees all active debriefs
    And each entry contains permitted data and identifies the related mission
    And management actions appear only for the mission's commander or an orga, judge, or admin

  Scenario: Listing deleted debriefs
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user requests the debrief list including deleted entries
    Then the list includes permitted active and deleted debriefs

  Scenario: Viewing debrief tiles
    Given a user is logged in
    And the user commands some missions or was operator in it or is an orga, judge, or admin
    When the user requests the debrief tile page
    Then the page shows tiles instead of a list
    And the tiles show active debriefs for missions the user commands
    And an orga, judge, or admin sees tiles for all active debriefs
    And each tile contains permitted debrief data
    And management actions appear only for the mission's commander or an orga, judge, or admin

  Scenario: Listing non-public debriefs without permission
    Given a user is logged in
    And the user is not a commander, orga, judge, or admin
    When the user requests a list or tile page of non-public debriefs
    Then access is denied and no debrief data is shown
