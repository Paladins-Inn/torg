Feature: Browse and filter the catalog
  As a reader
  I want to browse the catalog by area and filter it
  So that I find the entries I want to read

  Scenario: Browsing as an anonymous reader lists the free tier only
    Given No user is signed in
    And the catalog has entries of the free tier and of a product
    When The reader opens an area list
    Then Only entries granted by the free tier are listed
    And Entries of the product are not listed

  Scenario: Browsing as an owner lists the owned entries too
    Given A reader is signed in and owns a product
    When The reader opens an area list
    Then The free-tier entries and the entries of the owned product are listed

  Scenario: Filtering narrows the list
    Given A reader opens an area list
    When The reader enters a search text or selects a cosm, a tag, or another filter value of the area
    Then Only accessible entries that match are listed
    And The list goes back to its first page
    And The address of the page contains the filter

  Scenario: Paging through a long list
    Given An area list has more than 250 matching entries
    When The reader goes to another page
    Then The filter and the sorting are kept
    And The chosen page size applies to all lists of the session

  Scenario: Opening an unknown area
    Given No catalog area has the requested path
    When The reader opens it
    Then The not-found page is returned with status 404

  Scenario: Browsing fails due to a system error
    Given A reader opens an area list
    When The catalog cannot be read
    Then An error page is returned to the reader with status 500
