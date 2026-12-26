Feature: Using the REST API with an API key
  As a user with an API key
  I want to send requests to the REST API with the key
  So that a tool works with the roles of the key without a login at the identity provider

  Scenario: A request with a valid API key
    Given a user owns a valid API key
    When a client sends a request to the REST API with the key in the HTTP header X-API-Key
    Then the request works with the roles of the key that the user still holds, and with the ownership of the profile
    And the request is denied where a user with these roles is denied
    And a role of the key that the user lost is never used
    And the DCIS records the last use of the key at most once per minute
    And the request creates no HTTP session

  Scenario: A request when the roles of the profile are no longer recent
    Given a user owns a valid API key
    And the DCIS checked the roles of the user profile at the identity provider more than 15 minutes ago
    When a client sends a request with the key
    Then the DCIS reads the roles and the state of the account at the identity provider first
    And it stores changed roles with a history entry and uses them for the request

  Scenario: A request when the account is disabled or cannot be checked
    Given a user owns a valid API key
    And the roles of the user profile are no longer recent
    When a client sends a request with the key and the account is disabled or missing at the identity provider, or the identity provider does not answer
    Then the REST API answers 401

  Scenario: A request above the rate limit
    Given a user owns an API key with a rate limit
    When a client sends more requests with the key in one minute than the limit allows
    Then the REST API answers 429 with the header Retry-After in seconds and no body
    And the limit counts per pod of the DCIS

  Scenario: A request with a refused API key
    Given a client has an expired, revoked, wrong, or malformed key, the key of a locked or closed user profile, or a key whose digest key is no longer configured
    When the client sends a request with the key, also a request that needs no login
    Then the REST API answers 401 with the header WWW-Authenticate ApiKey

  Scenario: A request with an API key and a bearer token
    Given a client has an API key and a bearer token
    When the client sends a request with both
    Then the REST API answers 401

  Scenario: A key without a stored expiry
    Given a user owns an API key that the switch to torg-security copied without an expiry
    When a client sends a request with the key after its creation plus the maximum lifetime of its roles
    Then the REST API answers 401

  Scenario: A key of the first version
    Given a user owned an API key of the first version of the DCIS, stored as a plain SHA-256 digest
    When a client sends a request with the key after the switch to torg-security
    Then the REST API answers 401, because the switch did not copy the key
    And the user creates a new key on the page of the own user profile

  Scenario: A key of the profile of a locked user
    Given a user owns a valid API key
    And an admin locks the user profile of the user
    When a client sends a request with the key
    Then the REST API answers 401, and the key works again after the unlock

  Scenario: A request with a bearer token
    Given a client has a bearer token of the identity provider
    When the client sends a request with the token and without an API key
    Then the request works with the roles of the token, as before

  Scenario: The web UI and API keys
    Given a client has an API key
    When the client requests a page of the web UI with the key
    Then the key is ignored and the page needs the login of the web UI
