Feature: Viewing a mission
  As a user of the system
  I want to view an official mission
  So that I can read the operation's permitted details

  Scenario: Viewing a mission anonymously
    Given a user is not logged in
    And the mission is published
    When the user opens the mission detail page
    Then the page shows public mission data only and no management actions

  Scenario: Viewing a mission as an orga, judge, or admin
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user opens the mission detail page
    Then the page shows the mission data and edit actions
    And this holds for published and unpublished missions

  Scenario: Viewing an unpublished mission without permission
    Given a user is not logged in or is logged in without an orga, judge, or admin role
    And the mission is not published
    When the user opens the mission detail page
    Then access is denied and no mission data is shown

  Scenario: Viewing a mission that does not exist
    When a user opens a mission that does not exist
    Then the user receives a not-found message
