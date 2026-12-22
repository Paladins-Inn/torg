Feature: Listing briefings
  As a user of the system
  I want to list the briefings I may see
  So that I can find mission preparation information

  Scenario: Listing permitted briefings
    Given a user is logged in
    And the user commands some missions or is an orga, judge, or admin
    When the user requests the briefing list
    Then the list contains active briefings for missions the user commands
    And an orga, judge, or admin sees all active briefings
    And each entry contains permitted briefing data
    And management actions appear only for the mission's commander or an orga, judge, or admin

  Scenario: Listing deleted briefings as an orga, judge, or admin
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user requests the briefing list including deleted entries
    Then the list includes active and deleted briefings with all permitted data
    And each deleted entry offers a detail page and a restoration action

  Scenario: Listing deleted briefings as a commander
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the user commands briefings that are deleted
    When the user requests the briefing list including deleted entries
    Then the list includes those deleted briefings in a narrow view
    And each entry shows only the name or mission, date, location, status, and the deleted marker
    And no team, no debrief texts, and no note to operatives details are shown
    And each entry offers a restoration action but no detail page

  Scenario: Listing deleted briefings as another user
    Given a user is logged in or not logged in
    And the user is neither an orga, a judge, an admin, nor a commander with deleted briefings of their own
    When the user requests the briefing list including deleted entries
    Then no deleted briefing is listed

  Scenario: Viewing briefing tiles
    Given a user is logged in
    And the user commands some missions or is an orga, judge, or admin
    When the user requests the briefing tile page
    Then the page shows tiles instead of a list
    And the tiles show active briefings for missions the user commands
    And an orga, judge, or admin sees tiles for all active briefings
    And each tile contains permitted briefing data
    And management actions appear only for the mission's commander or an orga, judge, or admin

  Scenario: Listing non-public briefings without permission
    Given a user is logged in
    And the user is not a commander, orga, judge, or admin
    When the user requests a list or tile page of non-public briefings
    Then access is denied and no briefing data is shown
