Feature: Restrict the system information to the editor-in-chief
  As the operator of the Torg Codex
  I want only the editor-in-chief to maintain the system information
  So that the message above every page stays under editorial control

  Scenario: Opening the administration as editor-in-chief
    Given I am signed in to the administration with the role "ROLE_CHIEF_EDITOR"
    When I open the menu entry "System information" in the section "Site"
    Then I see the current message and the links "New system information" and "History"

  Scenario: Hiding the menu entry from other editors
    Given I am signed in to the administration as an editor with the role "ROLE_EDITOR_<codex-id>"
    When I open any administration page
    Then the sidebar shows no menu entry "System information"

  Scenario: Refusing other editors
    Given I am signed in to the administration as an editor with the role "ROLE_EDITOR_<codex-id>"
    When I open "/admin/system-information" or send a change of the system information
    Then the application answers with status 403
    And the system information does not change

  Scenario: Refusing visitors without an editorial login
    Given I am not signed in to the administration
    When I open "/admin/system-information"
    Then the application leads me to the editorial sign-in

  Scenario: Protecting the pages against forged requests
    Given I am signed in to the administration as editor-in-chief
    When a change of the system information arrives without the CSRF token
    Then the application answers with status 403
    And the system information does not change

  Scenario: Maintaining the system information through the REST API
    Given a client holds a bearer token with the role "ROLE_CHIEF_EDITOR"
    When the client sends a message to "/api/admin/system-information"
    Then the application answers with status 201 and all timestamps in UTC
    And a bearer token of another editor receives status 403
    And a request without a token receives status 401

  Scenario: Showing the date inputs in the time zone of the browser
    Given the browser of the editor-in-chief has sent its time zone
    When the editor-in-chief chooses the start date "2026-12-25" in the form
    Then the message appears at 00:00 on this date in the time zone of the browser
    And without a known time zone of the browser the application uses UTC
