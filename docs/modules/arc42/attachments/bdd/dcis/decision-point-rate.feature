Feature: Rating a campaign decision point
  As an orga or admin
  I want to give XP to the factions of a decision point when it is due
  So that the campaign rewards the factions and the world history is published

  Scenario Outline: Rating a due decision point
    Given a user is logged in with only the <role> role
    And the decision point is unrated and its target time has been reached
    And it has the factions alpha and bravo and a long text
    And the XP balance of faction alpha is 10 and of faction bravo is 0
    When the user rates the decision point with the following XP:
      | faction | XP |
      | alpha   | 3  |
      | bravo   | 5  |
    Then the rating, the awards, and the bookings are saved together
    And the XP balance of faction alpha is 13 and of faction bravo is 5
    And the awards of the decision point store the following XP and balances:
      | faction | XP | balance |
      | alpha   | 3  | 13      |
      | bravo   | 5  | 5       |
    And the decision point has the state rated
    And the history of faction alpha has the public entry "Booked 3 XP for world history <id>, balance 13"
    And the history of the decision point has the entry "Rated world history"
    And the missions, the debriefs, and the reports remain unchanged

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Rating with the value 0
    Given a user is logged in as an orga or admin
    And the decision point is due and has a long text
    When the user rates the decision point with 0 XP for every faction
    Then the decision point is rated
    And the XP balances remain unchanged
    And each faction has a public history entry for the booking of 0 XP

  Scenario: Rating without being bound to the evaluation
    Given a user is logged in as an orga or admin
    And the decision point is due and has a long text
    And no assigned mission or report has a result
    When the user rates the decision point with valid XP
    Then the rating is saved using the judgement of the user
    And no formula and no calculated XP are used

  Scenario: Reaching the target time without a rating
    Given an open decision point is unrated
    When its target time is reached
    Then its state is due
    And no rating, no XP, and no history text are created by the system

  Scenario: Rating before the target time
    Given a user is logged in as an orga or admin
    And the target time of the decision point has not been reached
    When the user attempts to rate the decision point
    Then the user receives a not-due error and the decision point remains unrated

  Scenario: Rating again
    Given a user is logged in as an orga or admin
    And the decision point is rated with 5 XP for faction alpha
    And the XP balance of faction alpha is 15 after the booking
    When the user rates the decision point again with 8 XP for faction alpha
    Then the XP balance of faction alpha is 18
    And the awards store 8 XP and the balance 18 for faction alpha
    And the history of faction alpha has the public entry "Booked 3 XP for world history <id>, balance 18"
    And the history of the decision point has the entry "Changed the rating of world history"

  Scenario: Rating again with a lower value
    Given a user is logged in as an orga or admin
    And the decision point is rated with 8 XP for faction alpha
    When the user rates the decision point again with 5 XP for faction alpha
    Then the balance of faction alpha is reduced by 3 XP
    And the history of faction alpha has the public entry of the booking of -3 XP

  Scenario: Rating again after other changes of the balance
    Given a user is logged in as an orga or admin
    And the decision point is rated and a judge has changed the balance of faction alpha afterwards
    When the user rates the decision point again with a different XP value for faction alpha
    Then only the difference of the two ratings is booked
    And the change of the judge remains in the balance

  Scenario: Rating again would make a balance negative
    Given a user is logged in as an orga or admin
    And the decision point is rated with 8 XP for faction alpha
    And a judge has set the balance of faction alpha to 2 afterwards
    When the user rates the decision point again with 0 XP for faction alpha
    Then the user receives the validation error that the balance of faction alpha would become negative
    And no XP is booked and the previous rating stays

  Scenario: Rating again at any time
    Given a user is logged in as an orga or admin
    And the decision point is rated and its target time lies in the past
    When the user rates the decision point again
    Then the new rating is accepted without a time condition

  Scenario: Keeping the factions of a rated decision point
    Given a user is logged in as an orga or admin
    And the decision point is rated
    When the user attempts to change its factions
    Then the user receives an error and the factions remain unchanged

  Scenario Outline: Publishing an invalid rating
    Given a user is logged in as an orga or admin
    And the decision point is due
    When the user rates the decision point with <invalid_data>
    Then the user receives validation errors
    And no XP is booked, no award is stored, and the decision point remains unrated

    Examples:
      | invalid_data                                 |
      | an empty long text                           |
      | no XP for one faction of the decision point  |
      | a negative XP value                          |
      | an XP value above 100000                     |
      | a non-numeric XP value                       |
      | an XP value that is not a whole number       |
      | two different XP values for one faction      |
      | XP for a faction outside the decision point  |

  Scenario: Rating a decision point that is not due and not rated
    Given a user is logged in as an orga or admin
    And the decision point is open
    When the user attempts to rate it
    Then the user receives a not-due error

  Scenario Outline: Rating without permission
    Given a user is logged in with only the <role> role
    When the user attempts to rate a decision point
    Then access is denied and the decision point, the awards, and the XP balances remain unchanged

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

  Scenario: Rating a decision point changed by another user
    Given a user is logged in as an orga or admin
    And the decision point has changed since the user opened it
    When the user rates the decision point
    Then the user receives a conflict notification
    And no XP is booked

  Scenario: Rating when the system fails
    Given a user is logged in as an orga or admin
    And the decision point is due
    When the user rates the decision point and the operation fails
    Then the user receives an error message
    And the decision point remains unrated with no award, no booking, and no history entry

  Scenario: Rating a decision point whose long text changed meanwhile
    Given a user is logged in as an orga or admin
    And the user has opened the rating page, which shows the long text that the rating publishes
    And another user has changed the long text since
    When the user rates the decision point
    Then the rating is refused with a conflict and nothing is published
    And the page shows the new long text, asks the user to read it, and keeps the input of the user
