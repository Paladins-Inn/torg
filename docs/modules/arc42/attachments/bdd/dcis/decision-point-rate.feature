Feature: Rating a campaign decision point
  As an orga or admin
  I want to publish history text and assign faction XP when a point reaches its deadline
  So that the campaign reacts to faction success without binding my judgement to reports

  Scenario Outline: Rating a decision point at its deadline
    Given a user is logged in with only the <role> role
    And the decision point is unrated and its deadline has been reached
    And it is assigned to factions alpha and bravo
    And the user can review eligible mission and report outcomes
    When the user publishes the history text and the following faction experience points:
      | faction | XP |
      | alpha   | 3  |
      | bravo   | 5  |
    Then the text and exactly those faction XP assignments are saved together
    And the decision point becomes rated and its published rating is publicly readable
    And underlying mission outcomes and reports remain unchanged
    And secret note associations remain undisclosed

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Rating without being bound to reported outcomes
    Given a user is logged in as an orga or admin
    And the unrated decision point's deadline has been reached
    And no assigned mission or report provides an eligible outcome
    When the user writes the history text and assigns valid XP to involved factions within the point's scope
    Then the rating is saved using the user's judgement
    And no mission, report, or calculated XP formula is required

  Scenario: Reaching a deadline without a completed rating
    Given an upcoming decision point is unrated
    When its deadline is reached
    Then it is due for rating by an orga or admin
    And no final history text or XP is published automatically

  Scenario: Rating before the deadline
    Given a user is logged in as an orga or admin
    And the decision point's deadline has not been reached
    When the user attempts to publish its final rating
    Then the user receives a deadline-not-reached error and the point remains unrated

  Scenario Outline: Publishing an invalid rating
    Given a user is logged in as an orga or admin
    And the unrated decision point's deadline has been reached
    When the user publishes a rating with <invalid_data>
    Then the user receives validation errors
    And no partial text or XP is published and the point remains unrated

    Examples:
      | invalid_data                       |
      | no published history text          |
      | no involved faction XP assignment  |
      | a missing XP amount                |
      | a non-numeric XP amount            |
      | conflicting XP for one faction     |
      | XP for a faction outside its scope |
      | an out-of-scope mission or report  |

  Scenario Outline: Rating without permission
    Given a user is logged in with only the <role> role
    When the user attempts to rate a decision point
    Then access is denied and the point and its published data remain unchanged

    Examples:
      | role      |
      | user      |
      | handler   |
      | commander |
      | judge     |

  Scenario: Rating anonymously
    Given a user is not logged in
    When the user attempts to rate a decision point
    Then authentication is required and no rating is saved

  Scenario: Rating when the system fails
    Given a user is logged in as an orga or admin
    And the unrated decision point's deadline has been reached
    When the user publishes text and XP and the operation fails
    Then the user receives an error message
    And the point remains unrated with no partial publication
