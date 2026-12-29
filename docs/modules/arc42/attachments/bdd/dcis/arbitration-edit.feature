Feature: Editing an arbitration
  As the preceding judge or an admin
  I want to edit an arbitration
  So that I can record the handling of the conflict

  Scenario: Editing an arbitration successfully
    Given a user is logged in
    And the user is the preceding judge of the arbitration or is an admin
    When the user saves valid changes to the arbitration
    Then the changes are saved

  Scenario: Editing an arbitration without permission
    Given a user is logged in
    And the user is not the preceding judge of the arbitration or an admin
    When the user attempts to edit the arbitration
    Then access is denied and the arbitration remains unchanged

  Scenario: Saving an arbitration changed by another user
    Given a user is logged in
    And the user is the preceding judge of the arbitration or is an admin
    And the saved arbitration has changed since the user opened it
    When the user saves their changes
    Then the last save wins, but a party that the other user removed does not come back
    And an arbitration that was concluded meanwhile remains unchanged, and the page shows a conflict notification

  Scenario: Editing an arbitration when the system fails
    Given a user is logged in
    And the user is the preceding judge of the arbitration or is an admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the arbitration remains unchanged

  Scenario: Adding a user pair to the blocklist as a judge
    Given a user is logged in
    And the user is a judge
    And the user is not the preceding judge of the arbitration
    And two users are parties to the arbitration
    When the judge adds that user pair to the arbitration-blocklist
    Then the user pair is saved with a reference to the arbitration
    And future gaming sessions cannot contain both users
    And the restriction applies in either order and regardless of their roles
    And the judge gains no rights to edit the rest of the arbitration

  Scenario: Removing a user pair from the blocklist as another judge
    Given a user is logged in
    And the user is a judge or admin
    And another judge added a user pair to the arbitration-blocklist
    When the user removes that user pair from the blocklist through the arbitration
    Then that arbitration's blocklist entry is removed
    And personal blacklists and briefing-specific handler blocks remain unchanged
    And blocklist entries linked to other arbitrations remain unchanged

  Scenario: Changing the arbitration-blocklist without permission
    Given a user is logged in
    And the user is not a judge or admin
    And the user is a party to the arbitration
    When the user attempts to add or remove a user pair in the blocklist
    Then access is denied and the blocklist remains unchanged

  Scenario: Changing the arbitration-blocklist when the system fails
    Given a user is logged in
    And the user is a judge or admin
    When the user saves a blocklist change and the operation fails
    Then the user receives an error message and the saved blocklist remains unchanged

  Scenario: Adding a user pair without an arbitration
    Given a user is logged in
    And the user is a judge or admin
    When the user attempts to add a user pair to the blocklist without an arbitration
    Then the user receives an error stating that an arbitration is required
    And no blocklist entry is created

  Scenario: Changing the arbitration-blocklist as a judge who is a party
    Given a user is logged in
    And the user is a judge but not an admin
    And the user is a party to the arbitration
    When the user attempts to add or remove a user pair in the blocklist
    Then access is denied because of the conflict of interest
