Feature: Download a card deck
  As a reader
  I want to download the cards of a deck as an archive
  So that I can use them at the table or in Foundry VTT

  Scenario: Downloading the owned cards
    Given A reader owns a source publication of a card deck
    When The reader requests the WebP, JPG, or Foundry archive
    Then The archive contains only the cards of the source publications the reader owns

  Scenario: Downloading as anonymous reader returns free cards only
    Given No user is signed in
    And A source publication of the deck belongs to the free tier
    When The reader requests the archive
    Then The archive contains only the free-tier cards

  Scenario: Downloading a deck without an owned source publication
    Given A reader owns no source publication of the deck
    When The reader requests the archive
    Then The request is denied with status 403
    And No archive is returned

  Scenario: Downloading an unknown deck
    Given No deck with the slug exists, or the deck has no source publication
    When The reader requests the archive
    Then A not-found response with status 404 is returned
