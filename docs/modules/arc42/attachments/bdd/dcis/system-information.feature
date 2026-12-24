Feature: System information in the DCIS
  As an administrator of the DCIS
  I want to maintain the system information in an admin menu
  So that all visitors learn about events such as maintenance windows

  Scenario: Finding the admin menu
    Given a user is logged in as an admin
    When the user opens any page of the DCIS
    Then the sidebar shows the admin menu with the entry "System information"
    And the entry opens the page of the current system information

  Scenario: Hiding the admin menu from everybody else
    Given a visitor is anonymous or logged in without the role admin
    When the visitor opens any page of the DCIS
    Then the sidebar shows no admin menu

  Scenario: Keeping everybody else out of the admin pages
    Given a user is logged in without the role admin
    When the user opens a page below "/admin/system-information"
    Then the DCIS leads the user back to the last page with the notification that the page is for administrators only
    And a visitor who is not logged in is led to the home page with the notification to log in

  Scenario: Creating or replacing the current message
    Given a user is logged in as an admin
    When the user enters the text in English, optional texts in the other languages, and optional dates
    And the user saves the form
    Then the message is the current message and the former current message is an old message
    And the page shows the toast "The system information is saved."
    And the bar above the content shows the text to every visitor within the time window

  Scenario: Entering dates in the time zone of the user
    Given a user is logged in as an admin with a time zone in the profile
    When the user enters a start date and an end date
    Then the message starts at 00:00:00 on the start date in that time zone
    And it ends at 23:59:59 on the end date in that time zone
    And the DCIS stores both times in UTC

  Scenario: Deleting the current message
    Given a user is logged in as an admin
    And a current message exists
    When the user chooses "Delete" and confirms the dialog
    Then the bar disappears
    And the page shows the toast "The system information is deleted."
    And the message stays in the history as an old message

  Scenario: Reading the history
    Given a user is logged in as an admin
    When the user opens the history of the system information
    Then the page lists the old messages, the most recently archived first
    And the list has a pager like the other lists
    And each entry leads to the detail view and to the form

  Scenario: Changing an old message
    Given a user is logged in as an admin
    When the user changes an old message and saves it
    Then the old message is changed and stays old, unless the new window has not ended
    And the page shows the toast "The system information is saved."

  Scenario: Rejecting a change that another admin made first
    Given two admins open the form of the same message
    When the second admin saves after the first
    Then the DCIS does not save the change
    And the page shows the warning toast that somebody changed the message in the meantime

  Scenario: Showing the bar to every visitor
    Given the current message is shown now
    When an anonymous visitor opens a page of the DCIS
    Then the bar shows the text in the language of the page
    And a page without a message in its time window shows no bar

  Scenario: Recording the author of a message
    Given a user is logged in as an admin
    When the user saves a new system information
    Then the message names the display name of the user as its author
    And a later change by another admin replaces the author with the display name of that admin
    And the history list and the detail view show the author

  Scenario: Recording the author of a message through the REST API
    Given an admin has a user profile
    When the admin saves a new system information through the REST API with a bearer token or an API key
    Then the DCIS finds the profile by the issuer and the subject of the caller
    And the message names the name of the profile as its author
    And a caller without a profile is named by the name of the login
