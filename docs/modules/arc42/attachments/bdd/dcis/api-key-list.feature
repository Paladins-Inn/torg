Feature: Listing API keys
  As a signed-in user
  I want to see the API keys of my user profile
  So that I know which keys exist, what they may do, and when they were last used

  Scenario: Listing the own API keys
    Given a user is logged in
    When the user opens the API keys tab of the own user profile
    Then the tab lists the keys of the profile, the newest first
    And each key shows its prefix, its description, its roles, its creation time, its expiry, its last use, and its rate limit
    And a key that the switch to torg-security copied without an expiry shows its creation plus the maximum lifetime of its roles
    And an expired key is marked as expired
    And no key shows its secret again

  Scenario: Listing the API keys of another user profile as a judge or admin
    Given a user is logged in
    And the user is a judge or admin
    When the user opens the API keys tab of another user profile
    Then the tab lists the metadata of the keys of the profile: prefix, description, roles, creation time, expiry, last use, and rate limit
    And no key shows its secret
    And the tab offers no button to create a key
    And only an admin gets a button to change a key, for its rate limit

  Scenario: Listing the API keys of another user profile without permission
    Given a user is logged in
    And the user does not own the user profile and is not a judge or admin
    When the user opens the user profile
    Then the page has no API keys tab
    And a direct request for the keys of the profile is denied, or answers like one for a missing profile if the user may not see it

  Scenario: Listing API keys without logging in
    Given a user is not logged in
    When the user requests the API keys of a user profile
    Then the web UI leads the user to the home page with the notice that a login is needed
