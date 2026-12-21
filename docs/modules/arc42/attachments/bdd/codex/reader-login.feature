Feature: Sign in and out as a DriveThruRPG reader
  As a reader
  I want to sign in with my DriveThruRPG API key and sign out again
  So that the Codex shows what I own

  Scenario: Signing in with a valid API key
    Given A reader owns products at DriveThruRPG
    When The reader submits a valid API key
    Then The session holds a ROLE_<codex-id> authority for every owned publication
    And The key is not stored

  Scenario: Signing in with an invalid API key
    Given A reader submits an invalid API key
    When The sign-in is checked
    Then An error message is shown and the session stays anonymous

  Scenario: Signing out
    Given A reader is signed in
    When The reader signs out
    Then The session and its authorities are removed
