Feature: Use the API-Key for authorization
  As a user of the system
  I want to use an API key for authorization to the API
  So I can access the API

  Scenario: Successful authorization with API key
    Given A user presents an api key
    And The api resource is protected by an authorization check
    When The specified api key exists
    Then The user is authenticated and authorized with the matching 'ISSUER' and 'SUBJECT' of the api key.

  Scenario: Failed authorization with API key due to non-existing api key
    Given A user presents an api key
    And The api resource is protected by an authorization check
    When The specified api key does not exist
    Then The user access is denied with ACCESS FORBIDDEN.

  Scenario: Failed authorization with api key due to unsufficient permissions
    Given A user presents an api key
    And The api resource is protected by an authorization check
    When The specified api key exists
    And The user does not have sufficient permissions for the requested resource
    Then The user access is denied with ACCESS FORBIDDEN.