Feature: User Login
  As registered user
  I want to log in to the application
  So that I can access the system's features

  Scenario: Opening a page of the DCIS that needs a login
    Given the user is not logged in
    When the user opens a page of the DCIS that needs a login
    Then the user is led to the home page with the notification that a login is needed
    And the notification offers a login button

  Scenario: Successful login with valid OIDC credentials
    Given the user was led to the home page of the DCIS from a page that needs a login
    When the user logs in with the button of the notification
    And the OIDC login is successful
    Then the requested page opens

  Scenario: Opening the editorial interface of the Torg Codex without a login
    Given the user is not logged in
    When the user opens a page below /admin of the Torg Codex
    Then the user is sent to the login page of the identity provider
    And the requested page opens after a successful login with an editorial role

  Scenario: Unsuccessful login due to invalid OIDC credentials
    Given the user is at the login page of the identity provider
    When the user enters invalid credentials
    Then the identity provider keeps the user at its login page and shows its error message
    And the application creates no login

  Scenario: Login to the editorial interface without an editorial role
    Given the user has valid OIDC credentials but no editorial role of the Torg Codex
    When the OIDC login returns to the Torg Codex
    Then the answer is 401
    And the user has no editorial session

  Scenario: Unsuccessful access due to insufficient permissions
    Given the user is logged in
    And the user does not have sufficient permissions for a page or an operation
    When the user opens the page or starts the operation
    Then the answer is 403
    And an object that the user may not see is treated like a missing object

  Scenario: Accessing a protected page while being logged in
    Given the user is logged in
    And the user has sufficient permissions to access the protected page
    When the user navigates to a protected page
    Then the user should be able to access the page without being redirected
