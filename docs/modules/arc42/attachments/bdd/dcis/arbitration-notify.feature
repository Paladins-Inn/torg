Feature: Notifying users about an arbitration
  As a party, a preceding judge, or an admin
  I want to be told by Discord or email about the steps of an arbitration
  So I do not have to look for them in the web UI.

  Scenario: Informing the parties about a new arbitration
    Given the notifications of the DCIS are switched on
    When an arbitration is created
    Then every active party gets a message with the name of the arbitration, their role, and a link
    And a party with a Discord ID gets it as a direct message first, and as an email only if that fails
    And a party without a Discord ID gets it as an email

  Scenario: Informing the new preceding judge
    Given the notifications of the DCIS are switched on
    When the automatic assignment or an admin assigns a preceding judge
    Then the judge gets a message that names the arbitration and says who assigned the judge

  Scenario: Informing the admins when no judge is free
    Given the notifications of the DCIS are switched on
    When the automatic assignment finds no judge free of conflicts
    Then every active admin gets a message that the arbitration needs a judge by hand

  Scenario: Informing the parties about the judgment
    Given the notifications of the DCIS are switched on
    When the preceding judge or an admin records the judgment
    Then every active party gets a message that the judgment is recorded

  Scenario: A user without an address gets nothing
    Given the notifications of the DCIS are switched on
    And a party has neither a Discord ID nor an email address
    When an arbitration is created
    Then the party gets no message and the arbitration is created as usual

  Scenario: The notifications are switched off
    Given the notifications of the DCIS are switched off
    When an arbitration is created, assigned, or concluded
    Then the DCIS sends no message and needs no delivery channel

  Scenario: A failing delivery does not change the arbitration
    Given the notifications of the DCIS are switched on
    When the delivery of a message fails permanently
    Then the arbitration stays as it was saved
