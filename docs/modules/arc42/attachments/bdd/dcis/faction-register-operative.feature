Feature: Registering an operative with a faction
  As the handler of an operative
  I want to register my operative with a faction
  So that the operative can participate in that faction's activities

  Scenario: Registering an operative with a faction successfully
    Given a user is logged in as the handler of an operative
    And the operative does not belong to a faction
    And the selected faction exists
    When the user registers the operative with the faction
    Then the operative belongs to the selected faction

  Scenario: Registering another handler's operative without permission
    Given a user is logged in
    And the user is not the handler of the operative
    When the user attempts to register the operative with a faction
    Then access is denied and the operative remains unchanged

  Scenario: Registering an operative that already belongs to another faction
    Given a user is logged in as the handler of an operative
    And the operative already belongs to another faction
    When the user attempts to register the operative with a different faction
    Then the user receives an error directing them to the transfer workflow
    And the operative's faction remains unchanged

  Scenario: Registering an operative with an unknown faction
    Given a user is logged in as the handler of an operative
    When the user selects a faction that does not exist
    Then the user receives a not-found message and the operative remains unchanged

  Scenario: Registering an operative when the system fails
    Given a user is logged in as the handler of an operative
    When the user registers the operative with a faction and the operation fails
    Then the user receives an error message and the operative remains unchanged
