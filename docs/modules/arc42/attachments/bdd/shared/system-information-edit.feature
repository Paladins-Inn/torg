Feature: Editing the system information
  As an administrator
  I want to change a system information, current or old
  So that I can correct a message or show an old message again

  Scenario: Correcting the text of the current system information
    Given I am logged in as administrator
    And there is a current system information
    When I change its English text and save the form
    Then the current system information shows the new text
    And the bar of every page shows the new text within one minute

  Scenario: Correcting an old message without changing its dates
    Given I am logged in as administrator
    And there is an old message
    When I open it from the history, change its text, and save the form
    Then the old message has the new text
    And it stays an old message
    And the current system information does not change

  Scenario: Showing an old message again by moving its time window
    Given I am logged in as administrator
    And there is an old message whose end date has passed
    When I open it from the history, set an end date in the future, and save the form
    Then the old message is the current system information again
    And the former current message is an old message

  Scenario: Moving the time window of an old message into the past
    Given I am logged in as administrator
    And there is an old message
    When I change its end date to yesterday and save the form
    Then it stays an old message

  Scenario: Keeping the exact time of a window that was set with the REST API
    Given I am logged in as administrator
    And the REST API set the start of a message to "2026-12-24T09:30:00Z"
    When I change only the text of the message in the form
    Then the start of the message stays "2026-12-24T09:30:00Z"

  Scenario: Editing a message that somebody else changed in the meantime
    Given I am logged in as administrator
    And another administrator saved the same message after I opened the form
    When I save the form
    Then the application rejects the change as a conflict
    And a toast asks me to reload the page and to enter my change again

  Scenario: Editing a system information with the REST API without its version
    Given I have a bearer token with the admin role of the application
    When I put a changed message without its version to the REST API of the system information
    Then the API answers 400 with the violation code "violation.required" at the field "version"
