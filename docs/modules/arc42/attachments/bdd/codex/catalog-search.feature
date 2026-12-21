Feature: Search the catalog
  As a reader
  I want to search the accessible catalog entries
  So that I find an entry by its name or text

  Scenario: Searching returns accessible entries only
    Given A reader may read some of the entries matching the search text
    When The reader searches for the text
    Then Only the accessible matching entries are listed
    And Matches of unowned entries are not revealed

  Scenario: Searching without a match
    Given No accessible entry matches the search text
    When The reader searches for the text
    Then An empty result is shown
