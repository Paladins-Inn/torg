Feature: Editing a report
  As the commander of a report, orga, judge, or admin
  I want to edit a report
  So that the account of the unplanned mission is accurate

  Scenario: Editing a report successfully
    Given a user is logged in
    And the user is the commander of the report or is an orga, judge, or admin
    When the user saves valid changes to the report
    Then the changes are saved
    And the report keeps its faction

  Scenario: Editing a report without permission
    Given a user is logged in
    And the user is neither the commander of the report nor an orga, judge, or admin
    When the user opens or submits the edit form of the report
    Then access is denied and the report remains unchanged

  Scenario: Saving a report changed by another user
    Given a user is logged in
    And the user is the commander of the report or is an orga, judge, or admin
    And the saved report has changed since the user opened it
    When the user saves their changes
    Then the form shows the message that someone else changed the report and asks the user to open it again
    And the changes of the user are not saved

  Scenario: Editing a report when the system fails
    Given a user is logged in
    And the user is the commander of the report or is an orga, judge, or admin
    When the user saves changes and the operation fails
    Then the user receives an error message and the report remains unchanged

  Scenario: Changing the faction of a report
    Given a user is logged in
    And the user is the commander of the report or is an orga, judge, or admin
    When the user opens the edit form of the report
    Then the form shows the faction of the report as text and offers no field to change it
    And saving the form keeps the faction of the report

  Scenario: Registering an operative from another faction for a report
    Given a user is logged in as the handler of an operative
    And the operative belongs to a faction different from the report's faction
    And the other participation checks pass
    When the user registers the operative for the report
    Then the registration is tentative and shows a special faction-mismatch note
    And the commander of the report, a judge, or an admin must explicitly approve before participation is recorded

  Scenario: Approving a report registration from another faction
    Given a user is logged in as the commander of a report
    And an operative from another faction has a tentative report registration
    And the other participation checks pass
    When the commander reviews the faction-mismatch note and explicitly approves participation
    Then the registration is confirmed and the operative is recorded as an operator in the report

  Scenario: Approving a report registration of the commander as handler of the operative
    Given a user is logged in as the handler of an operative
    And the commander of the report registered the operative for the report
    When the user approves the registration
    Then the registration is confirmed and the operative is recorded as an operator in the report
    And the histories of the operative and of the user profile of the user record the confirmation

  Scenario: Approving the own report registration
    Given a user is logged in as the commander of a report
    And the user registered an operative of another handler for the report
    When the user attempts to approve the registration
    Then access is denied, because the consent of the handler is missing
    And an orga can neither approve nor decline a report registration

  Scenario: Moving a report to a day on which its note to operatives is not active
    Given a user is logged in
    And the user commands the report
    And the report answers a note to operatives
    When the user changes the date of the report to a day on which the note is not active
    Then the user receives a validation error that the note is not active and the report remains unchanged

  Scenario: Writing the debrief of an operative in a report
    Given a user is logged in
    And the user is the commander of the report or is an orga, judge, or admin
    And an operative has a confirmed registration for the report
    When the user saves a description and a success state for the operative
    Then the report records the debrief of the operative
    And the debrief is visible to the commander, to an orga, judge, or admin, and to the handler of the operative

  Scenario: Writing the debrief of an operative without a confirmed registration
    Given a user is logged in
    And the user is the commander of the report or is an orga, judge, or admin
    And an operative has a tentative or declined registration for the report
    When the user saves a debrief for the operative
    Then the user receives the violation that the operative has no confirmed registration
    And the report remains unchanged

  Scenario: Editing the date of a report in the time zone of the user
    Given a report
    When its commander opens the form to edit the report
    Then the date field shows the day of the report in the time zone of the user
