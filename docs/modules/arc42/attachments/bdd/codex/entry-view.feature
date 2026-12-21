Feature: View a catalog entry
  As a reader
  I want to open the details of a catalog entry
  So that I can read its values and description

  Scenario: Viewing an accessible entry
    Given An entry is granted by the free tier or by an owned product
    When The reader opens the entry
    Then The details are shown, rendered through the markup pipeline

  Scenario: Viewing an unowned product entry returns a purchase teaser
    Given An entry is bound to a product the reader does not own
    When The reader opens the entry directly
    Then A purchase teaser is returned with status 403
    And The content of the entry is not revealed

  Scenario: Viewing an entry without publication assignment
    Given A product-bound entry has no publication assignment
    When The reader opens the entry
    Then The entry behaves like a missing entry with status 404
