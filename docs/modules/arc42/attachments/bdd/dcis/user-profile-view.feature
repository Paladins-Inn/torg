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
    And actions to edit, close, or restore the user profile follow its current state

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

  Scenario: Viewing the contact data and the identity of a user profile
    Given a user profile with an email address, a Discord ID, an issuer, and a subject
    When the owner, a judge, an admin, and another user open the user profile
    Then the owner and an admin see the email address and the Discord ID
    And only an admin sees the issuer and the subject
    And a judge and every other user see neither the contact data nor the identity

  Scenario: Opening the own user profile
    Given a user is logged in
    When the user opens /user-profile/me
    Then the user is led to the page of the own user profile, which shows the common data, the API keys, the history, and the Discord link

  Scenario: Viewing a locked or closed user profile
    Given a user profile is locked or closed
    When the owner, a judge, or an admin opens the user profile
    Then the page shows the status "Locked" or "Closed" and the actions that the viewer may use
    And every other user is told that the page does not exist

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
    Given a user profile that the viewer sees, also without a login if the profile is public
    When a user opens the details page of the profile with the query parameter "tab=operatives"
    Then the tab "Operatives" is open and lists the operatives of the profile in the selected faction as tiles
    When a user opens the details page with the former query parameter "tab=handler"
    Then the tab "Operatives" is open as well

  Scenario: The tabs of a user profile page
    Given a user opens a user profile that the user sees
    When the page shows its tabs
    Then every viewer sees the tab "Operatives"
    And the owner, the judges, and the admins also see the tabs "Blacklist" and "API keys"
    And the tab "History" shows to every viewer who reads the history of the profile
    And the tabs "Missions" and "Reports" show only on a profile with the role commander, to the owner, the judges, the admins, and the orgas
    And the tab "Commander factions" shows only on a profile with the role commander, to the owner, the judges, and the admins
    And a tab that the viewer does not see is missing, and its address answers like a missing profile

  Scenario: The former tab links
    Given a user follows an old link of a user profile with the query parameter "tab"
    When the user opens the link
    Then the web UI redirects to the page of the profile on /user-profile, with the tab open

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
