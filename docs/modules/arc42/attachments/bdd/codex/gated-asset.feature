Feature: Open a gated publication asset
  As a reader
  I want to open the files that belong to an owned publication
  So that I can use the material I bought

  Scenario: Opening an asset of an owned publication
    Given A reader owns the publication
    When The reader requests an asset of it
    Then The asset is returned

  Scenario: Opening an asset of an unowned publication
    Given A reader does not own the publication
    When The reader requests an asset of it
    Then Access is denied with status 403 and no content is revealed

  Scenario: Opening a path outside the asset folder
    Given A request path does not match the allowed pattern of asset paths
    When The reader requests it
    Then The request is rejected with status 404 before ownership is checked

  Scenario: Opening a missing asset of an owned publication
    Given A reader owns the publication
    When The reader requests a file that does not exist
    Then A not-found response with status 404 is returned
