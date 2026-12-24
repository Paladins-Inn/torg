Feature: Listing briefings
  As a user of the system
  I want to list the briefings I may see
  So that I can find mission preparation information

  Scenario: Listing permitted briefings
    Given a user is logged in
    When the user requests the briefing list
    Then the list contains the active briefings of the faction selected in the sidebar that the user may see
    And a user without a management role sees the briefings of published missions, the briefings the user commands, and the briefings with a registration of an own operative that is not declined
    And an orga, judge, or admin sees all active briefings
    And each entry contains permitted briefing data
    And the filter "Only my briefings as commander" limits the list to the briefings the user commands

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
    And each entry shows only the mission, date, location, faction, and the deleted marker
    And no team, no debrief texts, and no note to operatives details are shown
    And each entry offers a restoration action
    And following the entry loads no detail page but shows the toast that the page does not exist

  Scenario: Listing deleted briefings as another user
    Given a user is logged in
    And the user is neither an orga, a judge, an admin, nor a commander with deleted briefings of their own
    When the user requests the briefing list including deleted entries
    Then no deleted briefing is listed

  Scenario: Viewing the briefing list as tiles
    Given a user is logged in
    When the user requests the briefing list
    Then the list shows each briefing that the user may see as a tile
    And each tile links to the detail page of the briefing
    And no tile offers an edit action
    And the edit actions are on the detail page, for the commander of the briefing or an orga, judge, or admin only

  Scenario: Listing briefings anonymously
    Given a user is not logged in
    When the user requests the briefing list
    Then the user is led to the home page with the notification that a login is needed
    And no briefing data is shown

  Scenario: Listing briefings of unpublished missions without permission
    Given a user is logged in
    And the user is not an orga, judge, or admin
    And a briefing belongs to an unpublished mission
    And the user neither commands the briefing nor handles an operative registered for it
    When the user requests the briefing list
    Then the list does not show that briefing
