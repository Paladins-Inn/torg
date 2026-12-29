Feature: Setting, appointing, and resigning the roles of a user profile
  As a user of the system
  I want to decide my own handler and commander roles, appoint judges and orgas, and resign my judge or orga role
  So that every role has a clear owner and nobody gives themselves a role of trust

  Scenario: Becoming a commander on the own profile
    Given a user is logged in
    And the user does not have the commander role
    When the user checks the commander role on the own user profile and saves it
    Then the identity provider gives the user the commander role first
    And the user profile has the commander role afterwards
    And the history of the user profile records the granted role

  Scenario: Giving up the commander role on the own profile
    Given a user is logged in
    And the user has the commander role
    When the user unchecks the commander role on the own user profile and saves it
    Then the user profile no longer has the commander role
    And all other roles of the user profile stay

  Scenario: Giving up the handler role on the own profile
    Given a user is logged in
    When the user unchecks the handler role on the own user profile and saves it
    Then the identity provider removes the handler role first and the user profile no longer has it
    And the operatives of the user stay unchanged

  Scenario: Giving oneself a role of trust
    Given a user is logged in
    And the user is not an admin
    When the user tries to give the own user profile the judge, orga, or admin role
    Then access is denied and the roles of the user profile remain unchanged

  Scenario: Resigning as a judge
    Given a user is logged in
    And the user is a judge
    When the user resigns the judge role on the own user profile and confirms it
    Then the identity provider removes the judge role first
    And the user profile no longer has the judge role
    And the history of the user profile records the resignation

  Scenario: Resigning as an orga
    Given a user is logged in
    And the user is an orga
    When the user resigns the orga role on the own user profile and confirms it
    Then the user profile no longer has the orga role
    And the history of the user profile records the resignation

  Scenario: Resigning a role the profile does not have
    Given a user is logged in
    And the user is not a judge
    When the user tries to resign the judge role
    Then the request is rejected as invalid and the roles of the user profile remain unchanged

  Scenario: Resigning the role of another user
    Given a user is logged in
    When the user tries to resign a role of the user profile of another user
    Then access is denied and the roles of that user profile remain unchanged

  Scenario: An admin appoints an orga and a judge
    Given a user is logged in
    And the user is an admin
    When the admin gives another user profile the orga and the judge role
    Then the identity provider gives the user both roles first
    And the user profile has both roles afterwards
    And the history of the user profile records the granted roles

  Scenario: An admin removes any role
    Given a user is logged in
    And the user is an admin
    When the admin removes the orga, judge, commander, or admin role from another user profile
    Then the user profile no longer has the removed role

  Scenario: An orga appoints a judge
    Given a user is logged in
    And the user is an orga
    And the user may see the user profile of another user
    When the orga gives that user profile the judge role
    Then the user profile has the judge role
    And the role form of the orga shows the judge role only

  Scenario: An orga removes a judge
    Given a user is logged in
    And the user is an orga
    And another user profile has the judge role
    When the orga removes the judge role from that user profile
    Then the user profile no longer has the judge role

  Scenario: An orga cannot appoint an orga or an admin
    Given a user is logged in
    And the user is an orga
    When the orga tries to give another user profile the orga or the admin role
    Then access is denied and the roles of the user profile remain unchanged

  Scenario: A judge cannot appoint anyone
    Given a user is logged in
    And the user is a judge
    And the user is neither an orga nor an admin
    When the judge tries to give another user profile any role
    Then access is denied and the roles of the user profile remain unchanged

  Scenario: Changing the roles of a hidden user profile
    Given a user is logged in
    And the user may not see the user profile of another user
    When the user tries to change the roles of that user profile
    Then the user profile is reported as not found

  Scenario: Changing roles when the identity provider fails
    Given a user is logged in
    And the user may change a role of a user profile
    When the user changes the role and the identity provider fails
    Then the user receives an error message and the roles remain unchanged

  Scenario: Reloading the roles from the identity provider
    Given a user is logged in
    And the user is a judge or admin
    When the user reloads the roles of another user profile
    Then the user profile takes exactly the roles that the identity provider holds
    And the history of the user profile records the reload if the roles differ

  Scenario: A locked or closed user profile changes no role
    Given a user is logged in
    And the own user profile is locked or closed
    When the user attempts to add, remove, or resign a role of the own user profile
    Then access is denied and the roles of the user profile remain unchanged

  Scenario: Saving the roles of a user profile changed by another user
    Given a user is logged in
    And the user may change a role of a user profile
    And the user profile has changed since the user opened it
    When the user saves the roles
    Then only the roles that the user changed in the form are granted or revoked, so a revoked role does not come back

  Scenario: Removing the own admin role
    Given a user is logged in
    And the user is an admin
    When the admin removes the admin role from the own user profile
    Then the change is rejected, so that nobody locks the system out

  Scenario: A later login does not give the handler role back
    Given a user has removed the handler role from the own user profile
    When the user logs in again
    Then the user profile still has no handler role
    And the login asks the identity provider for the handler role only when it creates a user profile
