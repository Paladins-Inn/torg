Feature: Forget the Discord registration
  As a reader
  I want to forget my registration
  So that the bot no longer knows my ownership

  Scenario: Logging out
    Given A user is registered
    When The user runs /codex logout
    Then The registration is forgotten immediately
    And Only the user sees the confirmation

  Scenario: Registration expires
    Given A user registered 12 hours ago
    When The user runs a command
    Then The bot shows only free content
    And The answer carries the hint to register again with /codex register
