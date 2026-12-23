Feature: Undeleting a user profile
  As a user profile owner, judge, or admin
  I want to reactivate a user profile
  So that it is available for new gaming sessions again

  # Planned (to-do 26): the steps on role-specific profile fields or data are not implemented yet. ADR-056
  # defines no such fields; the user profile edits only its name, its visibility, and its blacklist.
  @planned
  Scenario: Undeleting own user profile successfully
    Given a user is logged in
    And the user owns the inactive user profile
    When the user undeletes the user profile
    Then the same user profile is active again
    And its shared user blacklist is preserved
    And role-specific fields follow the profile owner's current roles
    And restoring the user profile does not grant or change roles

  Scenario: Undeleting a user profile as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    And another user's user profile is inactive
    When the user undeletes that user profile
    Then the user profile is active again regardless of the profile owner's roles

  Scenario: Undeleting a user profile without permission
    Given a user is logged in
    And the user does not own the user profile and is not a judge or admin
    When the user attempts to undelete the user profile
    Then access is denied, or the user profile is reported as not found if the user may not see it, and it remains unchanged

  Scenario: Undeleting a user profile that does not exist
    Given a user is logged in
    And the user is a judge or admin
    When the user undeletes a user profile that does not exist
    Then the web UI leads the user to the home page with the notice that the page does not exist, and the REST API answers 404

  Scenario: Undeleting a user profile when the system fails
    Given a user is logged in
    And the user owns the user profile or is a judge or admin
    And the user profile is inactive
    When the user undeletes the user profile and the operation fails
    Then the user receives an error message and the user profile remains inactive
