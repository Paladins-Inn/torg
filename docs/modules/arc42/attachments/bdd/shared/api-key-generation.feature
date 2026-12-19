Feature: User API key generation
  As a user of the system
  I want to generate an API key for my account
  So I can authenticate with the API key to the API of the system

  Scenario: Successful generation of API key
    Given: A user with issuer 'ISSUER' and subject 'SUBJECT' exists
    When: the api key is generated successfully
    And: the api key can be stored in the database
    Then: The new api key is returned to the user

  Scenario: Failed generation of API key due to generation error
    Given: A user with issuer 'ISSUER' and subject 'SUBJECT' exists
    When: the api key generation fails due to an internal error
    Then: An error message is returned to the user

  Scenario: Failed generation of API key due to storage error
    Given: A user with issuer 'ISSUER' and subject 'SUBJECT' exists
    When: the api key is generated successfully
    And: the api key cannot be stored in the database due to an internal error
    Then: An error message is returned to the user