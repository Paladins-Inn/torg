Feature: Creating a user profile at the login or at the first use of the API
  As a handler, commander, orga, judge, or admin
  I want the system to create my user profile when I log in
  So that I can take part in the campaign without filling in a form

  Scenario: Creating the user profile at the first login
    Given a user logs in to the web UI for the first time
    And no user profile belongs to the issuer and subject of the login
    When the login starts the session
    Then the system creates one active user profile for the issuer and subject
    And the user profile takes the user name, the name, and the email address of the login
    And the user profile is not publicly visible
    And the history of the user profile starts with the entry "Profile created"

  Scenario Outline: Taking the roles of the login
    Given a user logs in to the web UI
    And the token of the login carries the <role> role
    When the login starts the session
    Then the new user profile has the <role> role and the role handler of a new profile
    And the session has the roles of the token and the role handler

    Examples:
      | role      |
      | handler   |
      | commander |
      | orga      |
      | judge     |
      | admin     |

  Scenario: Adding the missing handler role at the first login
    Given a user logs in to the web UI for the first time
    And the token of the login does not carry the handler role
    When the login creates the user profile and starts the session
    Then the user profile and the session have the role handler
    And the system adds the user to the group handler at the identity provider
    And the login writes no other role to the identity provider

  Scenario: Adding the handler role when the identity provider is unavailable
    Given a user logs in to the web UI for the first time
    And the token of the login does not carry the handler role
    And the identity provider does not accept the group handler
    When the login creates the user profile and starts the session
    Then the login succeeds, and the user profile and the session have the role handler
    And the next login takes the roles of the token and does not ask the identity provider again

  Scenario: Synchronising a known user profile at the login
    Given a user logs in to the web UI
    And a user profile belongs to the issuer and subject of the login
    And the roles or the user name of the login differ from the user profile
    When the login starts the session
    Then the user profile takes exactly the roles of the login and the user name of the login
    And the name, the email address, the visibility, the blacklist, and the state of the user profile remain unchanged
    And the history of the user profile records the granted and revoked roles or the new user name, and the login records the time of the role check for API keys

  Scenario: Logging in without a change
    Given a user logs in to the web UI
    And the roles and the user name of the login match the user profile of the issuer and subject
    When the login starts the session
    Then the user profile remains unchanged, except the time of the role check for API keys
    And no history entry is written

  Scenario: Logging in with a user name that belongs to another identity
    Given a user logs in to the web UI
    And the user name of the login belongs to the user profile of another issuer and subject
    When the login starts the session
    Then the login is refused with the error user_name_taken
    And no user profile is created or changed

  Scenario: Logging in with a locked user profile
    Given a user logs in to the web UI
    And an admin locked the user profile of the login
    When the login starts the session
    Then the login succeeds without any role, and the session carries the profile marked as inactive
    And the user profile still takes the roles and the user name of the login, as without the lock
    And the user reads the own user profile, and the profile stays locked

  Scenario: Logging in with a closed account
    Given a user logs in to the web UI
    And the user profile of the login is closed
    When the login starts the session
    Then the login succeeds without any role, and the session carries the profile marked as inactive
    And the user profile takes neither the roles nor the user name of the login
    And the user reads the own user profile and restores it, if the owner may restore it

  Scenario: Creating a user profile without a login
    Given a user is not logged in
    When the user opens the user profile pages
    Then no user profile is created
    And the system offers no form that creates a user profile

  Scenario: Creating a user profile when the system fails
    Given a user logs in to the web UI
    And the system cannot store the user profile
    When the login starts the session
    Then the login succeeds with the roles of the token only
    And the next login creates or synchronises the user profile

  Scenario: Creating the user profile at the first use of the API
    Given a user calls the REST API with a bearer token for the first time
    And no user profile belongs to the issuer and subject of the token
    When the system checks the bearer token
    Then the system creates one active user profile for the issuer and subject
    And the user profile takes the user name, the name, and the email address of the token
    And the user profile has exactly the roles of the token
    And the request has only the roles of the token
    And the system writes no role to the identity provider

  Scenario: Using the API with the bearer token of a locked or closed user profile
    Given a user calls the REST API with a bearer token
    And the user profile of the token is locked or closed
    When the system checks the bearer token
    Then the request has no role and owns no data of the DCIS
    And the user reads the own user profile at most
    And the system takes a lock or a closing into account within one minute

  Scenario: Using the API with a user name that belongs to another identity
    Given a user calls the REST API with a bearer token
    And the user name of the token belongs to the user profile of another issuer and subject
    When the system checks the bearer token
    Then the request is refused with the error user_name_taken
    And no user profile is created or changed

  Scenario: Creating a user profile in the time zone of the browser
    Given a user without a user profile
    And the browser of the user sent its time zone Europe/Berlin
    When the user signs in to the web UI for the first time
    Then the new user profile has the time zone Europe/Berlin

  Scenario: Creating a user profile without a known time zone
    Given a user without a user profile
    When the first login sends no time zone of the browser, or the profile is created by a bearer token of the REST API
    Then the new user profile has the time zone UTC
