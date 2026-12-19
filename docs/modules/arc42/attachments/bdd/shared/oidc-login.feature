Feature: User Login
  As registered user
  I want to log in to the application
  So that I can access the system's features

  Scenario: Successful login with valid OIDC credentials
    Given the user tries to access a protected page
    And the user is not logged in
    When the OIDC login is successful
    And the user has sufficient permissions to access the protected page
    Then the user should can access the protected page


  Scenario: Unsuccessful login due to invalid OIDC credentials during a session
    Given the user tries to access a protected page
    And the user is not logged in
    When the OIDC login fails due to invalid credentials
    Then the user stays at the page he is and gets a notification that the login failed


  Scenario: Unsucessful login due to invalid OIDC credentials without a session
    Given the user tries to access a protected page
    And the user is not logged in
    When the OIDC login fails due to invalid credentials
    Then the user should be redirected to the home page and a notification that the login failed

  Scenario: Unsuccessful login due to insufficient permissions
    Given the user tries to access a protected page
    And the user is not logged in
    When the OIDC login is successful
    And the user does not have sufficient permissions to access the protected page
    Then the user stays at the page he is and gets a notification that he is not authorized to access the protected page

  Scenario: Accessing a protected page while being logged in
    Given the user is logged in
    And the user has sufficient permissions to access the protected page
    When the user navigates to a protected page
    Then the user should be able to access the page without being redirected
