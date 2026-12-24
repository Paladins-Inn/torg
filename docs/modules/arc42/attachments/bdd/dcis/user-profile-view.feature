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

  Scenario: Opening the Operatives tab of a user profile
    Given A user profile has the role handler
    When A user opens the details page of the profile with the query parameter "tab=operatives"
    Then The tab "Operatives" is open and lists the operatives of the profile in the selected faction as tiles
    When A user opens the details page with the former query parameter "tab=handler"
    Then The tab "Operatives" is open as well

  Scenario: Showing the time zone of a user profile
    Given a user profile
    When the owner, a judge, or an admin views the profile
    Then the page shows the time zone of the profile with its current offset
    And other users do not see the time zone

  Scenario: Showing times in the time zone of the viewer
    Given a signed-in user whose profile has the time zone Europe/Berlin
    When the user views any page with dates or times
    Then every date and time shows in the time zone Europe/Berlin
    And an anonymous visitor sees them in the time zone of the browser, or in UTC without it
