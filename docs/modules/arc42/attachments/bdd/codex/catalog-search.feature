Feature: Search the catalog
  As a reader
  I want to search the accessible catalog entries of an area
  So that I find an entry by its name

  Scenario: Searching returns accessible entries only
    Given A reader may read some of the entries whose names contain the search text
    When The reader searches for the text in an area list
    Then Only the accessible matching entries are listed
    And Matches of unowned entries are not revealed

  Scenario: Searching without a match
    Given No accessible entry name contains the search text
    When The reader searches for the text
    Then An empty result is shown with a link to reset the filters
