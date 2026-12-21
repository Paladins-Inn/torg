Feature: Browse and filter the catalog
  As a reader
  I want to browse the catalog by area and filter it by cosm or tag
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

  Scenario: Filtering by cosm or tag narrows the list
    Given A reader opens an area list
    When The reader selects a cosm or a tag
    Then Only accessible entries with that cosm or tag are listed
    And The filter is kept while paging through the list

  Scenario: Browsing fails due to a system error
    Given A reader opens an area list
    When The catalog cannot be read
    Then An error page is returned to the reader
