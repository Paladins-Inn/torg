Feature: Maintain the user profiles of the Torg Codex
  As a user who signs in with the single sign-on
  I want a user profile with my name, my time zone, and my roles
  So that the Torg Codex names me in the administration and the admins manage my roles in one place

  Scenario: Creating the profile at the first sign-in
    Given a user signs in with the single sign-on for the first time
    When the sign-in succeeds
    Then the Torg Codex creates a user profile with the issuer, the subject, the user name, and the name of the token
    And the profile takes its roles from the groups below the parent group "torg-codex"

  Scenario: Signing in without a role group
    Given a user without any group below the parent group "torg-codex" signs in with the single sign-on
    When the user opens "/admin"
    Then the sign-in itself succeeds and the profile exists without roles
    And the application answers with status 403

  Scenario: Signing in with the DriveThruRPG API key only
    Given a reader signs in with the DriveThruRPG API key only
    When the sign-in succeeds
    Then the Torg Codex creates no user profile and stores no key

  Scenario: Changing the own name and time zone
    Given a user opens the own profile at "/user-profile/me"
    When the user saves a unique, non-blank name and a time zone
    Then the profile shows the new name and the time zone
    And the web UI shows times in the time zone of the profile
    And the history of the profile records the name change

  Scenario: Using an invalid or duplicate name
    Given a user saves a blank name, a name that is too long or contains control characters, or the name of another profile
    When the form is checked
    Then it is shown again with a diagnostic
    And the profile does not change

  Scenario: Opening the profile of another user
    Given a user without the role "ROLE_ADMIN" or "ROLE_CHIEF_EDITOR"
    When the user opens the profile of another user
    Then the application answers with status 403

  Scenario: Seeing the lean list as chief editor
    Given a chief editor who is no admin
    When the chief editor opens the list of the profiles or the profile of another user
    Then the application shows the name, the user name, and the roles
    And it shows no email address, Discord ID, or DriveThruRPG key of the other user

  Scenario: Granting a publication as chief editor
    Given a chief editor opens the profile of an editor
    When the chief editor grants the publication "<codex-id>"
    Then the Torg Codex adds the user to the group "/torg-codex/editors/<codex-id>" at the single sign-on first and to the profile afterwards
    And the history of the profile records the change

  Scenario: Granting the roles admin and chief-editor
    Given a chief editor who is no admin
    When the chief editor grants or revokes the role "admin" or "chief-editor"
    Then the application answers with status 403
    And the roles at the single sign-on and in the profile do not change

  Scenario: Removing the own admin role
    Given an admin opens the own profile
    When the admin revokes the own role "admin"
    Then the change is denied
    And the admin keeps the role

  Scenario: Locking a profile
    Given an admin locks the profile of a user
    When the user signs in again or sends a request with one of the profile API keys
    Then the profile gets no role at the sign-in
    And the API keys of the profile are refused

  Scenario: Revoking a role during a session
    Given a signed-in user has the role "admin" and the grants of two publications, and owns a publication as a reader
    When another admin revokes the role "admin" and one of the grants
    Then the next attempt of the user to change a profile is refused, and the role "admin" does not come back
    And at the latest one minute later the user reaches neither the administration nor the revoked publication
    And the user keeps the other publication and the reader ownership

  Scenario: Granting a role during a session
    Given a user is signed in
    When an admin grants the user a role
    Then the running session does not get the role
    And the user has the role after the next sign-in
