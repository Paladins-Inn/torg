Feature: Restrict the system information to the admins
  As the operator of the Torg Codex
  I want only the admins to maintain the system information
  So that the message above every page stays under the control of the administrators

  Scenario: Opening the administration as admin
    Given I am signed in with the single sign-on and have the role "ROLE_ADMIN"
    When I open the menu entry "System information" in the menu group "Administration"
    Then I see the current message and the links "New system information" and "History"

  Scenario: Hiding the menu entry from chief editors and editors
    Given I am signed in with the single sign-on as a chief editor or as an editor, without the role "ROLE_ADMIN"
    When I open any administration page
    Then the sidebar shows no menu entry "System information"

  Scenario: Refusing chief editors and editors
    Given I am signed in with the single sign-on with the role "ROLE_CHIEF_EDITOR" or "ROLE_EDITOR_<codex-id>", without the role "ROLE_ADMIN"
    When I open "/admin/system-information" or send a change of the system information
    Then the application answers with status 403
    And the system information does not change

  Scenario: Refusing visitors without a sign-in at the single sign-on
    Given I am not signed in with the single sign-on, also when I am signed in with my DriveThruRPG API key
    When I open "/admin/system-information"
    Then the application leads me to the sign-in of the single sign-on

  Scenario: Protecting the pages against forged requests
    Given I am signed in with the single sign-on as admin
    When a change of the system information arrives without the CSRF token
    Then the application answers with status 403
    And the system information does not change

  Scenario: Maintaining the system information through the REST API
    Given a client holds a bearer token or a profile API key in the header "X-API-Key" with the role "ROLE_ADMIN"
    When the client sends a message to "/api/admin/system-information"
    Then the application answers with status 201 and all timestamps in UTC
    And a bearer token or an API key without the role "ROLE_ADMIN" receives status 403
    And a request without a token and without an API key receives status 401

  Scenario: Showing the date inputs in the time zone of the profile
    Given the profile of the admin has a time zone, or the browser of the admin has sent its time zone
    When the admin chooses the start date "2026-12-25" in the form
    Then the message appears at 00:00 on this date in the time zone of the profile, otherwise in that of the browser
    And without a known time zone the application uses UTC
