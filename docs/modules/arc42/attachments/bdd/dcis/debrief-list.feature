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

  Scenario: Listing deleted debriefs as an orga, judge, or admin
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user requests the debrief list including deleted entries
    Then the list includes active and deleted debriefs with all permitted data
    And each deleted entry offers a detail page and a restoration action

  Scenario: Listing deleted debriefs as a commander
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the user commands briefings with debriefs that are deleted
    When the user requests the debrief list including deleted entries
    Then the list includes those deleted debriefs in a narrow view
    And each entry shows only the name or mission, date, location, status, and the deleted marker
    And no team, no debrief texts, and no note to operatives details are shown
    And each entry offers a restoration action but no detail page

  Scenario: Listing deleted debriefs as another user
    Given a user is logged in or not logged in
    And the user is neither an orga, a judge, an admin, nor a commander with deleted debriefs of their own
    When the user requests the debrief list including deleted entries
    Then no deleted debrief is listed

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
