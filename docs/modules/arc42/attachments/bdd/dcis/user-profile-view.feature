Feature: Viewing a user profile
  As a user of the system
  I want to view a user profile
  So that I can see common data and data for the profile owner's roles

  # Planned (to-do 26): the steps on role-specific profile fields or data are not implemented yet. ADR-056
  # defines no such fields; the user profile edits only its name, its visibility, and its blacklist.
  @planned
  Scenario: Viewing a user profile anonymously
    Given a user is not logged in
    And the user profile is marked as publicly visible
    When the user opens the user profile detail page
    Then the page shows public common data and public data for the profile owner's roles
    And no user blacklist or management actions are shown

  # Planned (to-do 26): the steps on role-specific profile fields or data are not implemented yet. ADR-056
  # defines no such fields; the user profile edits only its name, its visibility, and its blacklist.
  @planned
  Scenario Outline: Viewing own user profile for a role
    Given a user is logged in
    And the user owns the user profile
    And the user has only the <role> role
    When the user opens their user profile detail page
    Then the page shows common data, the shared user blacklist, and data for the <role> role
    And no fields for other roles are shown
    And actions to edit, deactivate, or restore the user profile follow its current state

    Examples:
      | role      |
      | handler   |
      | commander |
      | judge     |
      | orga      |
      | admin     |

  # Planned (to-do 26): the steps on role-specific profile fields or data are not implemented yet. ADR-056
  # defines no such fields; the user profile edits only its name, its visibility, and its blacklist.
  @planned
  Scenario: Viewing another user's profile as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user opens another user's user profile detail page
    Then the page shows common data, the shared user blacklist, and data for the profile owner's roles
    And the page offers user profile management actions

  Scenario: Viewing a non-public user profile without permission
    Given a user is logged in
    And the user does not own the user profile and is not a judge or admin
    And the user profile is not marked as publicly visible
    When the user opens the user profile detail page
    Then the user profile is reported as not found, like a missing one, and no user profile data is shown

  Scenario: Viewing a user profile that does not exist
    When a user opens a user profile that does not exist
    Then the user is led to the home page with the notice that the page does not exist
