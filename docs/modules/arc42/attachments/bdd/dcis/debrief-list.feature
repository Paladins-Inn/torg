Feature: Listing debriefs
  As a user of the system
  I want to list the debriefs I may see
  So that I can review mission outcomes

  Scenario: Listing permitted debriefs
    Given a user is logged in
    And the user commands some briefings, handles an operative with a confirmed registration, or is an orga, judge, or admin
    When the user requests the debrief list
    Then the list contains the active debriefs of the faction selected in the sidebar for briefings the user commands
    And it contains the active debriefs of briefings in which an operative of the user has a confirmed registration
    And an orga, judge, or admin sees all active debriefs
    And each entry identifies the related mission and shows the date and the success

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
    And each entry shows only the mission, date, success, and the deleted marker
    And no team, no debrief texts, and no note to operatives details are shown
    And each entry offers a restoration action
    And following the entry loads no detail page but shows the toast that the page does not exist

  Scenario: Listing deleted debriefs as another user
    Given a user is logged in
    And the user is neither an orga, a judge, an admin, nor a commander with deleted debriefs of their own
    When the user requests the debrief list including deleted entries
    Then no deleted debrief is listed

  Scenario: Viewing the debrief list as tiles
    Given a user is logged in
    When the user requests the debrief list
    Then the list shows each debrief that the user may see as a tile
    And each tile links to the detail page of the debrief
    And no tile offers an edit action
    And the edit actions are on the detail page, for the commander of the briefing or an orga, judge, or admin only

  Scenario: Listing non-public debriefs without permission
    Given a user is logged in
    And the user commands no briefing, handles no operative with a confirmed registration, and is not an orga, judge, or admin
    When the user requests the debrief list
    Then the list is empty
    And the user sees no debrief of other users

  Scenario: Listing debriefs anonymously
    Given a user is not logged in
    When the user requests the debrief list
    Then the user is led to the home page with the notification that a login is needed
