Feature: Revoking an API key
  As a signed-in user, judge, or admin
  I want to revoke an API key of my user profile, or as judge or admin of any user profile
  So that the key no longer gives access to the REST API

  Scenario: Revoking an own API key
    Given a user is logged in
    And the user owns an API key
    When the user revokes the key and confirms the question
    Then the DCIS deletes the key and shows the API keys tab again
    And a request with the key answers 401 at once
    And the history of the user profile gets a private entry that names the prefix of the key

  Scenario: Revoking an API key that does not exist
    Given a user is logged in
    When the user revokes a key that does not exist or belongs to another user profile
    Then the web UI leads the user back with the notice that the page does not exist
    And no key changes

  Scenario: Revoking the API key of another user profile as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user revokes a key of another user profile and confirms the question
    Then the DCIS deletes the key, and the history entry of the profile names the judge or admin as its creator

  Scenario: Revoking the API key of another user profile without permission
    Given a user is logged in
    And the user does not own the user profile and is not a judge or admin
    When the user attempts to revoke a key of the user profile
    Then access is denied and the key remains
