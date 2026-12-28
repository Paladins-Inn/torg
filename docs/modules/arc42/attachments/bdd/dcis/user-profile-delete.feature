Feature: Closing a user profile account
  As a user profile owner, judge, or admin
  I want to close a user profile account
  So that the account is blocked for everyone but its owner, the judges, and the admins, and its data is deleted after the retention period

  Scenario: Closing the own account successfully
    Given a user is logged in
    And the user owns the active user profile
    When the user chooses "Close my account" on the own user profile and confirms the question
    Then the account is closed and the closing time and the deletion deadline three years later are stored
    And the roles of the user profile stay, and the history of the user profile records "Account closed"
    And the closed account is excluded from the lists of everyone but the owner, the judges, and the admins
    And existing operatives, missions, debriefs, reports, and arbitrations remain recorded

  Scenario: Closing an account as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user chooses "Close account" on the user profile of another user and confirms the question
    Then the account is closed regardless of the roles of the profile owner
    And the history of the user profile names the judge or admin as the creator of the entry "Account closed"

  Scenario: An admin does not close the own account
    Given a user is logged in
    And the user is an admin
    When the user attempts to close the own account
    Then access is denied and the account remains unchanged, so that nobody locks the system out

  Scenario: A closed account is blocked
    Given the account of a user is closed
    When the user logs in, opens pages, or calls the REST API with a bearer token or an API key
    Then the login succeeds without any role, the API keys of the profile answer 401, and the user owns no data of the DCIS
    And the user reads the own user profile and writes nothing, except the restore of the own account and the sign-out
    And the account no longer appears in the lists of other users

  Scenario: Closing the account of a judge
    Given a user is logged in
    And the user profile of a judge that presides over an arbitration
    When the account of the judge is closed
    Then the arbitration loses the judge and gets a new preceding judge by the automatic assignment
    And the former judge never gets the case back

  Scenario: Setting a retention hold on a closed account
    Given a user is logged in
    And the user is an admin
    And the account of another user is closed
    When the admin sets the retention hold on the user profile
    Then the profile is not deleted after the retention period until the admin releases the hold
    And the history of the user profile records the retention hold, and releasing it records the release

  Scenario: Deleting a closed account after the retention period
    Given the account of a user has been closed for three years and no retention hold applies
    When the deletion runs
    Then the DCIS pseudonymises the data of the profile first, and then deletes the profile

  Scenario: Deleting a closed account removes the assignment of the operatives
    Given the user owns an active operative and an operative that was deleted by pseudonymizing it
    And the retention period of the closed account is over and no retention hold applies
    When the deletion runs
    Then both operatives are pseudonymized and retired and belong to the organisation without an owner
    And the history entries that the user wrote lose their creator and read "Removed by pseudonymization", also those of operatives that belong to another handler now
    And the legal entries about a consent lose only their creator and keep their text
    And an orga, a judge, or an admin can assign the operatives to another handler

  Scenario: Closing a user profile without permission
    Given a user is logged in
    And the user does not own the user profile and is neither a judge nor an admin
    When the user attempts to close the user profile
    Then the user profile is reported as not found, like a missing one, if the user may not see it
    And access is denied if the user may see it, and the user profile remains unchanged

  Scenario: Closing a user profile without logging in
    Given a user is not logged in
    When the user attempts to close a user profile
    Then the web UI leads the user to the home page with the notice that a login is needed, and the REST API answers 401
    And the user profile remains unchanged

  Scenario: Closing a user profile that does not exist
    Given a user is logged in
    And the user is a judge or admin
    When the user closes a user profile that does not exist
    Then the REST API answers 404
    And the web UI leads the user to the home page with the notice that the page does not exist

  Scenario: Closing an account when the system fails
    Given a user is logged in
    And the user owns the user profile or is a judge or admin
    When the user closes the account and the operation fails
    Then the user receives an error message and the user profile remains unchanged
