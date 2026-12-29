Feature: Change the campaign
  As an orga or admin
  I want to set the current Core Earth Date of the campaign
  So that every page shows the same day of the game world

  Scenario Outline: Changing the campaign
    Given a user is logged in as <role>
    When the user changes the Core Earth Date, the name, the text, or the factions of the campaign
    Then the campaign has the new values
    And a history entry records the change
    And other systems receive the event "dcis.campaign.updated"

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: A faction on both sides
    Given a user is logged in as an orga or admin
    When the user puts a faction on the side of the heroes and on the side of the villains
    Then the form shows the error at the factions and keeps the input

  Scenario: Another user changed the campaign in the meantime
    Given a user has opened the page of the campaign
    And another user has saved the campaign since
    When the user saves the form
    Then the campaign has the values of the user
    And the history shows both changes

  Scenario: Everybody else
    Given a user is neither an orga nor an admin, also with a role of one campaign only
    When the user opens the page of the campaign
    Then the user receives the page "Access denied"

  Scenario: Sending the campaign and its data objects again
    Given a user is logged in as an admin
    When the user sends all events of the campaign again
    Then other systems receive the event "updated" for the campaign and for every data object that is not deleted
    And no history entry is written
