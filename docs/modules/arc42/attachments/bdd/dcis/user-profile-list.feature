Feature: Listing user profiles
  As a user of the system
  I want to list user profiles or view them as tiles
  So that I can find campaign participants by their roles

  Scenario: Listing user profiles anonymously
    Given a user is not logged in
    When the user requests the user profile list
    Then the list contains only active user profiles marked as publicly visible
    And each entry contains public user profile data only
    And no blacklists or management actions are shown

  Scenario: Listing user profiles when logged in
    Given a user is logged in
    And the user is not a judge or admin
    When the user requests the user profile list
    Then the list contains active public user profiles and the user's own active user profile
    And the action to edit appears only for the user's own user profile
    And no user blacklists are shown

  Scenario: Listing user profiles as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user requests the user profile list
    Then the list contains all active user profiles
    And each entry offers the action to edit the user profile
    And the detail page of each user profile offers the action to deactivate or restore it

  Scenario: Listing inactive user profiles
    Given a user is logged in
    And the user is a judge or admin
    When the user requests the user profile list including inactive entries
    Then the list includes active and inactive user profiles

  # Planned (to-do 26): the steps on role-specific profile fields or data are not implemented yet. ADR-056
  # defines no such fields; the user profile edits only its name, its visibility, and its blacklist.
  @planned
  Scenario Outline: Filtering user profiles by role
    Given a user is not logged in
    When the user requests the public user profile list filtered by <role>
    Then each entry belongs to an active publicly visible user profile with the <role> role
    And each entry contains public common data and public data for the <role> role

    Examples:
      | role      |
      | handler   |
      | commander |
      | judge     |
      | orga      |
      | admin     |

  Scenario: Listing a user with several roles
    Given a user is not logged in
    And an active public user profile belongs to both a handler and a commander
    When the user requests the unfiltered public user profile list
    Then that user profile appears once with both roles

  Scenario: Viewing user profile tiles anonymously
    Given a user is not logged in
    When the user requests the user profile tile page
    Then the page shows tiles instead of a list
    And each tile contains public data for an active publicly visible user profile
    And no blacklists or management actions are shown

  Scenario: Viewing user profile tiles when logged in
    Given a user is logged in
    And the user is not a judge or admin
    When the user requests the user profile tile page
    Then the page shows tiles for active public user profiles and the user's own active user profile
    And the action to edit appears only for the user's own user profile
    And no user blacklists are shown

  Scenario: Viewing user profile tiles as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user requests the user profile tile page including inactive entries
    Then the page shows tiles instead of a list for all active and inactive user profiles
    And each tile offers the action to edit the user profile, and inactive user profiles carry the marker "Deactivated"
