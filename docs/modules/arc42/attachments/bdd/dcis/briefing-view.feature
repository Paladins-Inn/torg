Feature: Viewing a briefing
  As a user of the system
  I want to view a briefing
  So that I can prepare for the mission

  Scenario: Viewing a briefing successfully
    Given a user is logged in
    And the user is the commander of the briefing or is an orga, judge, or admin
    When the user opens the briefing detail page
    Then the page shows the briefing data, its team, and the related mission
    And the page offers actions to edit and delete the briefing, and to write its debrief while it has none

  Scenario: Viewing a briefing of a published mission
    Given a user is logged in
    And the user is neither the commander of the briefing nor an orga, judge, or admin
    And the mission of the briefing is published, or the user handles an operative with a registration that is not declined
    When the user opens the briefing detail page
    Then the page shows the briefing data, its team, and the related mission
    And the page shows the commander only to a handler of an operative with a registration that is not declined
    And the page offers no action to edit the briefing

  Scenario: Viewing a non-public briefing without permission
    Given a user is logged in
    And the user is not the commander of the briefing, an orga, a judge, or an admin
    And the mission of the briefing is not published
    And the user handles no operative with a registration for the briefing that is not declined
    When the user opens the briefing detail page
    Then the user is led to the home page with the notification that the page does not exist
    And no briefing data is shown

  Scenario: Viewing a briefing that does not exist
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user opens a briefing that does not exist
    Then the user is led to the home page with the notification that the page does not exist

  Scenario: Viewing a deleted briefing as a commander
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the briefing is deleted
    When the user opens the briefing detail page
    Then the user is led to the home page with the notification that the page does not exist
    And no briefing data is shown

  Scenario: Viewing a briefing anonymously
    Given a user is not logged in
    When the user opens the briefing detail page
    Then the user is led to the home page with the notification that a login is needed

  Scenario: Showing the date of a briefing in the time zone of the reader
    Given a briefing that its commander entered for 19:00 in the time zone Europe/Berlin
    And a reader whose time zone is America/New_York
    When the reader opens the briefing
    Then the date shows 13:00 with the abbreviation of the time zone of the reader
    And the page also shows the date in the time zone of the commander with the id Europe/Berlin
    And a reader in the time zone of the commander sees no second date

  Scenario: Viewing the personal ratings of the team on the briefing page
    Given the briefing has a debrief that rates its confirmed operatives
    And a user is logged in as a handler of one of these operatives
    And the user is neither the commander of the briefing, an orga, a judge, nor an admin
    When the user opens the briefing
    Then the team shows the success level and the text below the tile of the own operative
    And the team shows no rating below the tiles of the operatives of other handlers
    And the commander, an orga, a judge, and an admin see the ratings of all operatives
