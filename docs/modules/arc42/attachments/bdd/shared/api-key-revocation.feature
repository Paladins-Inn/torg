Feature: Revocation of API keys
  As a user of the system
  I want to revoke an API key for my account
  So I can prevent further authentication with the revoked API key to the API of the system

  Scenario: Successful revocation of API key
    Given A user with issuer 'ISSUER' and subject 'SUBJECT' exists
    And The specified api key with issuer 'ISSUER' and subject 'SUBJECT' exists
    When The api key is revoked successfully
    Then The revoked api key cannot be used for authentication anymore
    And The the user gets a confirmation that there is no api key.

  Scenario: Failed revocation of API key due to non-existing api key
    Given A user with issuer 'ISSUER' and subject 'SUBJECT' exists
    And No api key with issuer 'ISSUER' and subject 'SUBJECT' exists
    When The api key revocation is attempted
    Then The user gets a confirmation that there is no api key.

  Scenario: Failed revocation of API key due to revocation error
    Given A user with issuer 'ISSUER' and subject 'SUBJECT' exists
    And The specified api key with issuer 'ISSUER' and subject 'SUBJECT' exists
    When The api key revocation fails due to an internal error
    Then An error message is returned to the user
