Feature: Viewing a mission
  As a user of the system
  I want to view an official mission
  So that I can read the operation's permitted details

  Scenario: Viewing a mission anonymously
    Given a user is not logged in
    And the mission is published
    When the user opens the mission detail page
    Then the page shows the mission data and no management actions
    And the page has no tab Briefings

  Scenario: Viewing a mission when logged in
    Given a user is logged in
    And the mission is published
    When the user opens the mission detail page
    Then the tab Briefings shows the briefings of the mission that the user may see
    And it shows the confirmed operatives of these briefings and the commanders that the user may see

  Scenario: Viewing a mission as an orga, judge, or admin
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user opens the mission detail page
    Then the page shows the mission data and the actions to edit, delete, and assign factions
    And this holds for published and unpublished missions

  Scenario: Viewing an unpublished mission without permission
    Given a user is not logged in or is logged in without an orga, judge, or admin role
    And the mission is not published
    When the user opens the mission detail page
    Then the user is led to the home page with the notification that the page does not exist
    And no mission data is shown

  Scenario: Viewing a mission that does not exist
    When a user opens a mission that does not exist
    Then the user is led to the home page with the notification that the page does not exist
