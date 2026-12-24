Feature: Creating the system information
  As an administrator
  I want to create a system information
  So that all visitors see my message in a fixed bar above the content

  Scenario: Creating the first system information
    Given I am logged in as administrator
    And there is no current system information
    When I open the admin menu entry "System information" and choose "New system information"
    And I enter an English text, a German text, a start date, and an end date
    And I save the form
    Then the message is the current system information
    And the application stores the start as 00:00:00 and the end as 23:59:59 of the dates in my time zone, in UTC
    And a toast confirms that the system information is saved

  Scenario: Replacing the current system information
    Given I am logged in as administrator
    And there is a current system information
    When I create a new system information
    Then the new message is the current system information
    And the former message is an old message in the history

  Scenario: Creating a system information without a time window
    Given I am logged in as administrator
    When I create a system information without start and end date
    Then the bar shows the message at once and until it is deleted

  Scenario: Creating a system information without the text in the default language
    Given I am logged in as administrator
    When I create a system information with a German text only
    Then the form shows the error "This value is required." at the English text
    And the current system information does not change

  Scenario: Creating a system information with an end before the start
    Given I am logged in as administrator
    When I create a system information whose end date is before its start date
    Then the form shows the error "The end must be after the start." at the end date

  Scenario: Creating a system information without the admin role
    Given I am logged in without the admin role of the application
    When I try to create a system information in the web interface or with the REST API
    Then the application denies the request
    And the admin menu does not show the entry "System information"

  Scenario: Creating a system information with the REST API
    Given I have a bearer token with the admin role of the application
    When I post the texts and the start "2026-12-24T00:00:00Z" to the REST API of the system information
    Then the API answers 201 with the new current message and its location
    And every timestamp of the answer is UTC with the suffix Z

  Scenario: Creating a system information with a local time in the REST API
    Given I have a bearer token with the admin role of the application
    When I post the start "2026-12-24T00:00:00+01:00" to the REST API of the system information
    Then the API answers 400 with the violation code "violation.date-time" at the field "start"
