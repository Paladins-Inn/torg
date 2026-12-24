Feature: Deleting the system information
  As an administrator
  I want to delete the current system information
  So that the bar disappears before the end of its time window

  Scenario: Deleting the current system information
    Given I am logged in as administrator
    And there is a current system information
    When I open it, choose "Delete", and confirm the dialog
    Then there is no current system information
    And the message stays stored as an old message in the history
    And the bar disappears from every page within one minute
    And a toast confirms that the system information is deleted

  Scenario: Deleting without a current system information
    Given I have a bearer token with the admin role of the application
    And there is no current system information
    When I delete the current message with the REST API of the system information
    Then the API answers 404

  Scenario: Old messages are never purged
    Given I am logged in as administrator
    When I open an old message
    Then the detail view offers no delete button
