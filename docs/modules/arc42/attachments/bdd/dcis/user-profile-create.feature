Feature: Creating a user profile
  As a handler, commander, judge, or admin
  I want to create my user profile
  So that I can participate in the campaign with data for my roles

  Scenario: Creating an user profile without a role
    Given a user is logged in
    And the user does not have any roles
    And the user does not have a user profile
    When the user attempts to create their user profile with valid data
    Then The user profile is created with role handler

  Scenario Outline: Creating a user profile for a role
    Given a user is logged in
    And the user has the <role> role
    And the user does not have a user profile
    When the user creates their user profile with valid data
    Then one active user profile is created for the user
    And the user profile contains common data and fields for the <role> role
    And creating the user profile does not grant or change roles

    Examples:
      | role      |
      | handler   |
      | commander |
      | judge     |
      | orga      |
      | admin     |

  Scenario: Creating one user profile for several roles
    Given a user is logged in
    And the user is both a handler and a commander
    And the user does not have a user profile
    When the user creates their user profile with valid data
    Then one user profile contains common, handler, and commander data
    And the user has one shared blacklist of users

  Scenario: Creating a user profile without logging in
    Given a user is not logged in
    When the user attempts to create a user profile
    Then access is denied and no user profile is created

  Scenario: Creating another user's profile without permission
    Given a user is logged in
    And the user is not a judge or admin
    When the user attempts to create another user's user profile
    Then access is denied and no user profile is created

  Scenario: Creating a user profile with invalid or duplicate data
    Given a user is logged in
    When the user submits invalid data or attempts to create a second user profile
    Then the user receives an error message and no user profile is created

  Scenario: Creating a user profile when the system fails
    Given a user is logged in
    When the user creates their user profile and the operation fails
    Then the user receives an error message and no partial user profile is saved
