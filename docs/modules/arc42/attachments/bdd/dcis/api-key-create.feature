Feature: Creating an API key
  As a signed-in user
  I want to create an API key for my user profile
  So that a tool can use the REST API with the roles that I choose

  Scenario: Creating an API key with a description, roles, and an expiry
    Given a user is logged in
    And the user opens the API keys tab of the own user profile
    When the user creates an API key with a description, some of the own roles, and an expiry date in the future
    Then the DCIS shows the whole key once, together with its prefix, its description, its roles, and its expiry
    And the page tells the user to copy the key now and names the HTTP header X-API-Key
    And the DCIS stores only the prefix and a keyed digest of the key with the id of its server key, never the key
    And the key has no rate limit
    And the history of the user profile gets a private entry that names the prefix of the key

  Scenario: The form of a new API key
    Given a user is logged in
    When the user opens the form of a new API key
    Then the form offers the own roles and preselects those that are not judge, admin, or orga
    And the form proposes the last day of the maximum lifetime of a key without a privileged role as expiry
    And the hint below the description says that the owner, judges, and admins recognise the key by it

  Scenario: Creating an API key without a role
    Given a user is logged in
    When the user creates an API key with a description, without a role, and with an expiry date
    Then the key works only with the rights of every signed-in user

  Scenario: Creating an API key beyond the maximum lifetime
    Given a user is logged in
    When the user creates an API key with an expiry beyond the maximum lifetime of its roles: two years for a key with only handler, commander, or no role, three months for a key with judge, admin, or orga
    Then the form shows the maximum lifetime at the expiry field, keeps the input, and answers 422
    And no API key is created

  Scenario: Creating an API key with invalid data
    Given a user is logged in
    When the user creates an API key without a description, with a description longer than 200 characters, without an expiry date, with an expiry date in the past, or with a role that the user does not hold
    Then the form shows the errors at the fields, keeps the input, and answers 422
    And no API key is created

  Scenario: Creating an API key for another user profile
    Given a user is logged in
    And the user does not own the user profile, even as judge or admin
    When the user attempts to create an API key for the user profile
    Then access is denied, or the request answers like one for a missing profile if the user may not see it
    And no API key is created

  Scenario: Creating an API key for a locked or closed user profile
    Given a user is logged in
    And the own user profile is locked or closed
    When the user attempts to create an API key
    Then access is denied and no API key is created

  Scenario: Creating an API key without logging in
    Given a user is not logged in
    When the user attempts to create an API key
    Then the web UI leads the user to the home page with the notice that a login is needed
