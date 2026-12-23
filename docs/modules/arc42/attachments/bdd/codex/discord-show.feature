Feature: Show an entry on Discord
  As a reader
  I want to show an entry as a card in Discord
  So that I can share and read it in the channel

  Scenario: Showing an entry in a direct message
    Given A user is registered
    When The user runs /codex show in a direct message
    Then The full card is shown

  Scenario: Showing an entry in a server channel
    Given A user runs /codex show in a channel
    When The entry is granted to the user
    Then Everyone sees the front side and who asked
    And The full card is shown only to the user

  Scenario: Showing an entry in a server channel without public cards
    Given The public channel cards are switched off
    When A user runs /codex show in a channel
    Then The full card is shown only to the user

  Scenario: Showing an unowned entry
    Given The entry is bound to an unowned product
    When The user runs /codex show
    Then A purchase teaser names the publications that unlock the entry
    And No content of the entry is shown
