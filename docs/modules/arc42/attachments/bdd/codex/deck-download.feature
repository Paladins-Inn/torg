Feature: Download a card deck
  As a reader
  I want to download the cards of a deck as an archive
  So that I can use them at the table or in Foundry VTT

  Scenario: Downloading the owned cards
    Given A reader owns a product with a card deck
    When The reader requests the WebP, JPG, or Foundry archive
    Then The archive contains the cards the reader owns

  Scenario: Downloading as anonymous reader returns free cards only
    Given No user is signed in
    When The reader requests the archive
    Then The archive contains only the free-tier cards

  Scenario: Downloading an unknown deck
    Given No deck with the slug exists
    When The reader requests the archive
    Then A not-found response is returned
