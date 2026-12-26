Feature: Locking and unlocking a user profile
  As an admin
  I want to lock the user profile of another user
  So that the user no longer acts in the DCIS until I unlock the profile again

  Scenario: Locking the user profile of another user
    Given a user is logged in
    And the user is an admin
    When the admin chooses "Lock profile" on the user profile of another user and confirms the question
    Then the user profile is locked and shows the status "Locked"
    And the history of the user profile records "Profile locked" and names the admin as its creator
    And the roles, the blacklist, the operatives, and the API keys of the user profile stay stored

  Scenario: Unlocking a user profile
    Given a user is logged in
    And the user is an admin
    And a user profile is locked
    When the admin chooses "Unlock profile" on the user profile
    Then the user profile is active again
    And the history of the user profile records "Profile unlocked"
    And the next login takes the roles of the identity provider as usual

  Scenario: An admin does not lock the own profile
    Given a user is logged in
    And the user is an admin
    When the admin attempts to lock the own user profile
    Then access is denied and the user profile remains active

  Scenario: Locking a user profile without being an admin
    Given a user is logged in
    And the user is not an admin
    When the user attempts to lock or unlock a user profile, also as judge or orga
    Then access is denied, or the user profile is reported as not found if the user may not see it
    And the user profile remains unchanged

  Scenario: Locking a user profile that does not exist
    Given a user is logged in
    And the user is an admin
    When the admin locks a user profile that does not exist
    Then the web UI leads the user to the home page with the notice that the page does not exist, and the REST API answers 404

  Scenario: Locking a locked user profile
    Given a user is logged in
    And the user is an admin
    And a user profile is locked
    When the admin locks the user profile again
    Then nothing changes and no history entry is written

  Scenario: Logging in with a locked user profile
    Given the user profile of a user is locked
    When the user logs in to the web UI
    Then the login succeeds without any role
    And the user reads the own user profile, which shows the status "Locked"

  Scenario: A user profile that is locked during a session
    Given a user is logged in with roles
    And an admin locks the user profile of the user
    When the user sends the next request, at the latest one minute after the lock
    Then the request has no role and owns no data of the DCIS
    And the session is not changed, and a request after the unlock has the roles of the login again

  Scenario: A locked user profile cannot be read by the others
    Given a user profile is locked
    When another user who is neither an admin nor a judge lists or opens the user profile
    Then the list does not contain it, and the page is reported as not found

  Scenario Outline: A locked or closed user profile writes nothing
    Given a user is logged in
    And the own user profile is locked or closed
    When the user attempts <write>
    Then access is denied and nothing changes

    Examples:
      | write                                                |
      | to edit the own user profile or its blacklist        |
      | to change a role, also by self-service               |
      | to create, change, or revoke an API key              |
      | to create, edit, or delete an operative              |
      | to create or edit a briefing, a report, or a debrief |
      | to upload or import an image                         |
      | to add an entry to the history of a user profile     |

  Scenario: A locked or closed user profile reads
    Given a user is logged in
    And the own user profile is locked or closed
    When the user opens pages or calls the REST API with a read request
    Then the request answers as for a user without roles
    And the user reads the own user profile

  Scenario: A closed owner restores the own account
    Given a user is logged in
    And the own user profile is closed
    When the user restores the own account or signs out
    Then both requests work, although the user profile is inactive

  Scenario: A locked user profile uses no API key
    Given a user owns an API key
    And an admin locks the user profile of the user
    When a client sends a request with the key, also a request that needs no login
    Then the REST API answers 401 with the header WWW-Authenticate ApiKey
    And the key works again after the unlock
