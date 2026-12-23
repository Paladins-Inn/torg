Feature: Sign in and out as a DriveThruRPG reader
  As a reader
  I want to sign in with my DriveThruRPG API key and sign out again
  So that the Codex shows what I own

  Scenario: Signing in with a valid API key
    Given A reader owns products at DriveThruRPG
    When The reader submits a valid API key
    Then The reader is led to the home page
    And The session gains a ROLE_<codex-id> authority for every owned publication
    And The authorities come at once from the library cache or arrive while the library loads in the background
    And The key is not stored

  Scenario: Signing in with an invalid API key
    Given A reader submits an invalid API key
    When The sign-in is checked
    Then The sign-in page is shown again with status 401 and an error message
    And The session stays anonymous

  Scenario: Signing in while DriveThruRPG is not reachable
    Given A reader submits an API key
    When DriveThruRPG cannot be reached
    Then The sign-in page is shown again with status 503 and a message to try again later

  Scenario: Signing out
    Given A reader is signed in
    When The reader signs out
    Then The session and its authorities are removed
    And The sign-in page confirms the sign-out

  Scenario: Calling the reader REST API with an API key
    Given A client sends its DriveThruRPG API key in the header Authorization: ApiKey <key>
    When The client calls the reader REST API
    Then The request uses the ownership of the key without a session
    And An invalid key is answered with status 401
