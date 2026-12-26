Feature: Restoring a user profile account
  As a user profile owner, judge, or admin
  I want to restore a closed account
  So that the user profile is available for gaming sessions again

  Scenario: Restoring the own account successfully
    Given a user is logged in
    And the user owns the closed user profile
    When the user chooses "Restore account" on the own user profile
    Then the same user profile is active again
    And its blacklist, its roles, its operatives, and its history are preserved
    And the history of the user profile records "Account restored"
    And restoring the user profile does not grant or change roles

  Scenario: Restoring an account as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    And the account of another user is closed
    When the user chooses "Restore account" on that user profile
    Then the user profile is active again regardless of the roles of the profile owner
    And the history of the user profile names the judge or admin as the creator of the entry "Account restored"

  Scenario: Restoring an account that is not closed
    Given a user is logged in
    And the user may restore the user profile
    And the user profile is active or locked
    When the user restores the user profile
    Then nothing changes and no history entry is written
    And a locked profile stays locked until an admin unlocks it

  Scenario: The roles after a restore
    Given the account of a user was closed and is restored
    When the user logs in again
    Then the user profile takes exactly the roles of the identity provider
    And the user owns the operatives of the profile again

  Scenario: Restoring a user profile without permission
    Given a user is logged in
    And the user does not own the user profile and is neither a judge nor an admin
    When the user attempts to restore the user profile
    Then the user profile is reported as not found, like a missing one, if the user may not see it
    And access is denied if the user may see it, and the user profile remains closed

  Scenario: Restoring a user profile without logging in
    Given a user is not logged in
    When the user attempts to restore a user profile
    Then the web UI leads the user to the home page with the notice that a login is needed, and the REST API answers 401

  Scenario: Restoring a user profile that does not exist
    Given a user is logged in
    And the user is a judge or admin
    When the user restores a user profile that does not exist
    Then the web UI leads the user to the home page with the notice that the page does not exist, and the REST API answers 404

  Scenario: Restoring a user profile when the system fails
    Given a user is logged in
    And the user owns the user profile or is a judge or admin
    And the user profile is closed
    When the user restores the user profile and the operation fails
    Then the user receives an error message and the user profile remains closed
