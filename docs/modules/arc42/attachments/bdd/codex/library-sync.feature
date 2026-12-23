Feature: Synchronise the DriveThruRPG library
  As a signed-in reader
  I want to reload my library and control a running synchronisation
  So that newly bought products appear in the Codex

  Scenario: Reloading the library
    Given A reader is signed in
    When The reader starts a reload
    Then The library is read again in the background and the authorities are updated
    And A running synchronisation of the same key is not replaced

  Scenario: Cancelling a running synchronisation
    Given A synchronisation is running
    When The reader cancels it
    Then The session loses every publication role at once and keeps the free tier
    And The rest of the library is not read
    And A notification tells the reader to use Reload Library to load the publications again

  Scenario: Resuming an interrupted synchronisation
    Given A synchronisation stopped without its worker ending it
    When The browser of the reader or the next request of the session asks for it
    Then It restarts with the token of the session
    And The publications already unlocked stay available

  Scenario: Reloading as anonymous reader
    Given No user is signed in
    When A reload is requested
    Then The reader is sent to the sign-in page
