Feature: Deleting a user profile
  As a user profile owner, judge, or admin
  I want to deactivate a user profile
  So that the user profile is no longer available for new gaming sessions

  Scenario: Deleting own user profile successfully
    Given a user is logged in
    And the user owns the user profile
    When the user deletes the user profile
    Then the user profile is inactive and excluded from active user profile lists
    And the user profile cannot be used for new gaming sessions
    And existing operatives, missions, debriefs, reports, and arbitrations remain recorded

  Scenario: Deleting a user profile as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user deletes another user's user profile
    Then the user profile is inactive regardless of the profile owner's roles
    And the profile owner's roles remain unchanged

  Scenario: Deleting a user profile without permission
    Given a user is logged in
    And the user does not own the user profile and is not a judge or admin
    When the user attempts to delete the user profile
    Then access is denied, or the request answers like one for a missing profile if the user may not see it, and the user profile remains unchanged

  Scenario: Deleting a user profile without logging in
    Given a user is not logged in
    When the user attempts to delete a user profile
    Then the web UI leads the user to the home page with the notice that a login is needed, and the REST API answers 401
    And the user profile remains unchanged

  Scenario: Deleting a user profile that does not exist
    Given a user is logged in
    And the user is a judge or admin
    When the user deletes a user profile that does not exist
    Then the REST API answers 204, as if the operation succeeded
    And the web UI leads the user to the home page with the notice that the page does not exist

  Scenario: Deleting a user profile when the system fails
    Given a user is logged in
    And the user owns the user profile or is a judge or admin
    When the user deletes the user profile and the operation fails
    Then the user receives an error message and the user profile remains unchanged
