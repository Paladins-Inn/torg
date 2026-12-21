Feature: Synchronise the DriveThruRPG library
  As a signed-in reader
  I want to reload my library and control a running synchronisation
  So that newly bought products appear in the Codex

  Scenario: Reloading the library
    Given A reader is signed in
    When The reader starts a reload
    Then The library is read again and the authorities are updated

  Scenario: Cancelling a running synchronisation
    Given A synchronisation is running
    When The reader cancels it
    Then The roles found so far stay and the rest is not read

  Scenario: Resuming a cancelled synchronisation
    Given A synchronisation was cancelled
    When The reader resumes it
    Then It continues with the missing publications

  Scenario: Reloading as anonymous reader
    Given No user is signed in
    When A reload is requested
    Then The reader is sent to the sign-in
