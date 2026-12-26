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
    And the user is neither a judge nor an admin
    When the user requests the user profile list
    Then the list contains the active public user profiles and the own user profile
    And the action to edit appears only for the own user profile
    And no user blacklists are shown

  Scenario: Listing user profiles as a judge
    Given a user is logged in
    And the user is a judge
    When the user requests the user profile list
    Then the list contains all active user profiles, without their email addresses, Discord IDs, issuers, and subjects
    And each entry offers the action to edit the user profile
    And the detail page of each user profile offers the action to close the account or to restore it

  Scenario: Listing user profiles as an admin
    Given a user is logged in
    And the user is an admin
    When the user requests the user profile list
    Then the list contains all active user profiles
    And each entry offers the action to edit the user profile
    And the detail page of each user profile of another user offers the actions to lock or unlock it, to close or restore the account, and to set the retention hold

  Scenario: Listing locked and closed user profiles
    Given a user is logged in
    And the user is a judge or admin
    When the user requests the user profile list with the filters "Include locked profiles" and "Include closed accounts"
    Then the list includes active, locked, and closed user profiles
    And each entry shows its status Active, Locked, or Closed

  Scenario: Requesting locked or closed user profiles without permission
    Given a user is logged in
    And the user is neither a judge nor an admin
    When the user requests the user profile list with the filter "Include locked profiles" or "Include closed accounts"
    Then access is denied and the list shows nothing of the filtered profiles

  Scenario: Listing user profiles as an orga
    Given a user is logged in
    And the user is an orga
    When the user requests the user profile list
    Then the list contains the active public user profiles and the own user profile only, because an orga has no rights on the profiles of other users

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
    And the user is neither a judge nor an admin
    When the user requests the user profile tile page
    Then the page shows tiles for the active public user profiles and the own user profile
    And the action to edit appears only for the own user profile
    And no user blacklists are shown

  Scenario: Viewing user profile tiles as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user requests the user profile tile page including locked and closed entries
    Then the page shows tiles instead of a list for all active, locked, and closed user profiles
    And each tile offers the action to edit the user profile, and locked and closed user profiles carry the status "Locked" or "Closed"

  Scenario: Switching between the table and the tiles
    Given a user requests the user profile list
    When the user chooses the other view in the title bar of the list
    Then the page shows the list as tiles or as a table
    And the filter and the pager keep the chosen view
