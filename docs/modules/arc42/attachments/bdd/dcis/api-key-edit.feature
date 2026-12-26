Feature: Changing an API key
  As the owner of an API key, or as an admin
  I want to change the roles, the expiry, or the rate limit of an API key
  So that the key keeps doing what the tool needs, and no more

  Scenario: Changing the roles and extending the expiry of an own API key
    Given a user is logged in
    And the user owns an API key
    When the user changes the description, the roles, and the expiry of the key within the maximum lifetime counted from today
    Then the DCIS stores the changes and leads back to the API keys tab
    And the secret of the key stays the same
    And the history of the user profile gets a private entry that names the prefix, the roles, the expiry, and the rate limit

  Scenario: Making an API key privileged with a late expiry
    Given a user is logged in
    And the user owns an API key with an expiry more than three months ahead
    When the user gives the key the role judge, admin, or orga and keeps the expiry
    Then the form shows the maximum lifetime at the expiry field and answers 422
    And the key keeps its roles and its expiry

  Scenario: A role that the owner lost
    Given a user owns an API key with a role
    And the user no longer holds the role
    When the user opens the form of the key
    Then the form no longer offers the role, and saving the form removes it from the key

  Scenario: Changing the rate limit as an admin
    Given a user is logged in
    And the user is an admin
    When the user sets the rate limit of an API key of any user profile to a number of requests per minute, or to -1 for no limit
    Then the DCIS stores the rate limit and leads back to the API keys tab
    And the form offers the admin no change of the description, the roles, or the expiry of a key of another user

  Scenario: Changing an API key with invalid data
    Given a user is logged in
    When the user sends the form of a key with invalid data, or an admin sends a rate limit that is not -1 and not between 1 and 100000
    Then the form shows the errors at the fields, keeps the input, and answers 422

  Scenario: Changing an API key of a locked or closed user profile
    Given a user is logged in
    And the own user profile is locked or closed
    When the user attempts to change the description, the roles, or the expiry of a key
    Then access is denied and the key remains unchanged

  Scenario: Changing an API key without permission
    Given a user is logged in
    And the user does not own the key and is not an admin
    When the user attempts to change the key
    Then access is denied, also for a judge, who lists and revokes keys but changes none
