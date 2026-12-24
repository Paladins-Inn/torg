Feature: History of the system information
  As an administrator
  I want to see the old messages of the system information
  So that I can look up, correct, or show again what the visitors were told

  Scenario: Listing the old messages
    Given I am logged in as administrator
    And there are more old messages than fit on one page
    When I open the admin menu entry "System information" and choose "History"
    Then the history lists the old messages, the most recently archived first
    And each row shows the beginning of the text, the start, the end, and the time of archiving in my time zone
    And the pager of the other lists leads to the further pages

  Scenario: Opening an old message
    Given I am logged in as administrator
    When I choose a message in the history
    Then the detail view shows its state, its time window, its timestamps, and its rendered text in each language

  Scenario: Opening the form of an old message
    Given I am logged in as administrator
    When I choose "Edit" at a message in the history
    Then the form shows the texts, the dates, and the version of the message

  Scenario: Listing the old messages with the REST API
    Given I have a bearer token with the admin role of the application
    When I read the history of the REST API of the system information
    Then the API answers with one page of old messages in UTC, the most recently archived first

  Scenario: Reading the history without the admin role
    Given I am logged in without the admin role of the application
    When I try to open the history in the web interface or with the REST API
    Then the application denies the request
