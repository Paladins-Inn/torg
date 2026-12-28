Feature: Editing a user profile
  As a user profile owner, judge, or admin
  I want to edit a user profile and its shared blacklist
  So that the name, the visibility, the time zone, and the blacklist stay current and incompatible users are not scheduled together

  # Planned (to-do 26): the role-specific profile fields are not implemented yet. ADR-056 defines no such fields;
  # the user profile edits only its name, its visibility, and its blacklist.
  @planned
  Scenario Outline: Editing a user profile for a role
    Given a user is logged in
    And the user owns the user profile
    And the user has the <role> role
    When the user saves valid changes to common data and fields for the <role> role
    Then the changes are saved in the same user profile
    And the user's roles remain unchanged

    Examples:
      | role      |
      | handler   |
      | commander |
      | judge     |
      | orga      |
      | admin     |

  # Planned (to-do 26): the role-specific profile fields are not implemented yet. ADR-056 defines no such fields;
  # the user profile edits only its name, its visibility, and its blacklist.
  @planned
  Scenario: Editing another user's profile as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user edits another user's user profile
    Then the editable role-specific fields follow the profile owner's roles
    And valid changes are saved without changing the profile owner's roles

  Scenario: Editing the common data of a user profile
    Given a user is logged in
    And the user owns the user profile or is a judge or admin
    When the user saves a valid name, a visibility, and a time zone
    Then the changes are saved in the same user profile, and the history records the names of the changed fields
    And the email address, the Discord ID, the issuer, and the subject stay unchanged, and the roles stay unchanged

  Scenario: Editing a user profile without permission
    Given a user is logged in
    And the user does not own the user profile and is not a judge or admin
    When the user attempts to edit the user profile or its blacklist
    Then access is denied, or the user profile is reported as not found if the user may not see it, and it remains unchanged

  Scenario: Editing a locked or closed user profile
    Given a user is logged in
    And the user profile is locked or closed
    When the owner attempts to edit the user profile or its blacklist
    Then access is denied and the user profile remains unchanged
    And a judge or admin edits the profile of another user as for an active one

  # Planned (to-do 26): the role-specific profile fields are not implemented yet. ADR-056 defines no such fields;
  # the user profile edits only its name, its visibility, and its blacklist.
  @planned
  Scenario: Editing fields for a role the profile owner does not have
    Given a user is logged in
    And the user owns the user profile or is a judge or admin
    And the profile owner does not have the commander role
    When the user submits changes to commander-specific fields
    Then the changes are rejected and the user receives an error message
    And the user profile and the profile owner's roles remain unchanged

  Scenario: Saving a user profile changed by another user
    Given a user is logged in
    And the user owns the user profile or is a judge or admin
    And the saved user profile has changed since the user opened it
    When the user saves their changes
    Then the changes are rejected and the user receives a conflict message
    And the saved user profile remains unchanged
    And the user opens the user profile again to see the intervening changes before repeating their own

  Scenario Outline: Adding a user to the shared blacklist
    Given a user is logged in
    And the user owns the user profile
    And the user has the <role> role
    When the user adds another user to their user profile's blacklist
    Then the other user is saved in the shared user blacklist
    And future session scheduling cannot place both users in the same gaming session
    And the restriction applies regardless of either user's roles

    Examples:
      | role      |
      | handler   |
      | commander |
      | judge     |
      | orga      |
      | admin     |

  Scenario: Removing a user from the shared blacklist
    Given a user is logged in
    And the user owns the user profile
    And another user is on the user profile's blacklist
    When the user removes the other user from the blacklist
    Then the other user is removed from the saved blacklist
    And the other user's blacklist, arbitration-blocklist, and briefing-specific handler blocks remain unchanged

  Scenario: Changing roles without losing the shared blacklist
    Given a user is logged in
    And the user owns the user profile
    And the user's roles have changed at the identity provider
    When the user logs in to the web UI again
    Then the user profile takes exactly the roles of the identity provider
    And the common data and shared user blacklist remain unchanged

  Scenario: Editing a user profile when the system fails
    Given a user is logged in
    And the user owns the user profile or is a judge or admin
    When the user saves profile or blacklist changes and the operation fails
    Then the user receives an error message and the saved user profile remains unchanged

  Scenario: The handler role can be removed from a user profile
    Given a user is logged in
    When the owner or an admin removes the handler role from the user profile
    Then the user profile no longer has the handler role
    And the operatives of the user profile stay unchanged

  Scenario: Changing the time zone of a user profile
    Given a user is logged in with a user profile
    When the user chooses the time zone America/New_York in the searchable time zone select of the profile form and saves
    Then the profile has the time zone America/New_York
    And every page shows dates and times to the user in this time zone

  Scenario: Changing the time zone to an unknown zone
    Given a user is logged in with a user profile
    When the user saves the profile with a time zone that is not in the list
    Then the form shows a validation error and the time zone stays unchanged

  Scenario Outline: Seeing the result of a change of a user profile
    Given a user is logged in and may change the user profile
    When the user <action> and the change succeeds
    Then the page of the user profile shows one success toast that says what happened
    And a reload of the page shows no second toast

    Examples:
      | action                                                    |
      | saves the form of the profile                             |
      | saves or removes the DriveThruRPG API key                 |
      | removes the link to Discord                               |
      | saves, resigns, or reloads roles                          |
      | locks, unlocks, closes, or restores the profile           |
      | sets or releases the retention hold                       |
      | creates, changes, or revokes an API key                   |
      | saves the blacklist or the factions of a commander        |

  Scenario: Opening an address with an unknown message
    Given a user opens a user profile with an unknown code of a message in the address
    Then the page shows no toast
