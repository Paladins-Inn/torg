Feature: The REST API of the user profiles
  As a client of the REST API of the DCIS
  I want to read and change user profiles through the shared contract /api/user-profile
  So that tools work with the profiles of the DCIS as they do with the profiles of every application of the Torg Platform

  Scenario: Using the shared contract
    Given a client calls the REST API with a bearer token or an API key
    When the client requests /api/user-profile with the media type application/vnd.1.3.6.1.4.1.33132.1.v1+json
    Then the DCIS answers with the shared contract of torg-security, with the role names in lower case
    And no former version of the contract is available next to it

  Scenario: The operations of the contract
    Given a client calls the REST API with a bearer token or an API key
    When the client uses the operations of the contract
    Then the contract offers the list, /me, one profile, the change of a profile, the change and the reload of the roles, the resignation of a role, lock, unlock, close, restore, the retention hold, and the history with its manual entries
    And the REST API offers no operation for API keys, so that a leaked key cannot create further keys

  Scenario: Reading the own profile
    Given a client calls the REST API with a bearer token or an API key of a user
    When the client requests /api/user-profile/me
    Then the response is the profile of the user, which the call creates for a new identity of a bearer token

  Scenario: Reading a user profile that the caller may not see
    Given a client calls the REST API
    And the caller may not see the user profile
    When the client requests, changes, or closes the user profile, or requests one of its sub-resources
    Then the REST API answers 404, like for a missing profile

  Scenario: Changing a user profile without permission
    Given a client calls the REST API
    And the caller sees the user profile and may not make the change
    When the client sends the change
    Then the REST API answers 403 and the user profile remains unchanged

  Scenario: Changing a user profile that changed in the meantime
    Given a client calls the REST API
    And the client holds an outdated version of the user profile
    When the client sends a change with the outdated version
    Then the REST API answers 409 and the user profile remains unchanged

  Scenario: Changing a user profile with invalid data
    Given a client calls the REST API
    When the client sends a change with invalid data or an unknown role
    Then the REST API answers 422 with the violations and the user profile remains unchanged

  Scenario: Reading the sub-resources of the DCIS
    Given a client calls the REST API, with or without a credential
    When the client requests /api/user-profile/<id>/operatives or /api/user-profile/<id>/commander-factions of a publicly visible profile
    Then the REST API answers with the data, because both reads need no login
    And the other sub-resources of the DCIS follow the rules of the tabs of the profile page

  Scenario: Using the API with an outdated client
    Given a client uses the former profile contract of the DCIS
    When the client sends a request to /api/user-profile
    Then the request fails, because the contract changed at once, without a parallel old version and without a deprecation period
    And the release notes of the DCIS name the change as incompatible
