Feature: Register on Discord
  As a reader
  I want to register my DriveThruRPG API key with the Discord bot
  So that the bot shows what I own

  Scenario: Registering with a valid key
    Given A user opens /codex register
    When The user submits a valid API key in the private form
    Then The registration lives in memory for 12 hours
    And The key is not stored

  Scenario: Registering with an invalid key
    Given A user submits an invalid key
    When The key is checked
    Then An error message is shown only to the user
