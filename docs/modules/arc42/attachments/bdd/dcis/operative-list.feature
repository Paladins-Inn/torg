Feature: List the operatives of a faction
  As a visitor of the DCIS
  I want to list the operatives of the faction selected in the sidebar as tiles
  So that I can find an operative and open its detail page

  Scenario: Listing of operators when an user is not logged in
    Given A user is not logged in
    When The user requests the list of the operatives
    Then The page shows a tile for each active operative of the faction selected in the sidebar
    And Each tile shows the portrait, the name, the clearance, the cosm, and the occupation, and links to the detail page
    And The page offers no button to create an operative
    And No tile offers an action to edit the operative or to change its state

  Scenario: Listing of operators when an user is logged in but is no handler, judge, or admin
    Given A user is logged in
    When The user requests the list of the operatives
    Then The page shows a tile for each active operative of the faction selected in the sidebar
    And The page offers the button "Register New Operative"
    And No tile offers an action to edit the operative or to change its state

  Scenario: Listing of operators when an user is a handler of some operators
    Given A user is logged in
    And the user is the handler of some operatives
    When The user requests the list of the operatives
    Then The page shows the own operatives and the operatives of other handlers of the selected faction alike
    And No tile offers an action to edit the operative or to change its state
    And The detail page of an own operative offers the action to edit it

  Scenario: Listing of operators when the user is an orga or admin
    Given A user is logged in
    And the user is an orga or admin
    When The user requests the list of the operatives
    Then The page shows a tile for each active operative of the faction selected in the sidebar
    And No tile offers an action to edit the operative or to change its state
    And The detail page of every operative offers the action to edit it

  Scenario: Listing retired operatives
    Given A user is logged in or not
    When The user requests the list of the operatives with the filter "Include retired"
    Then The page shows the active and the retired operatives of the selected faction
    And Each retired operative carries the marker "Retired"
    And The request is never denied, whatever the role of the user

  Scenario: Filtering and paging the list of the operatives
    Given A user opens the list of the operatives
    When The user filters by name, cosm, or clearance
    Then The page replaces the tiles with the operatives that match, without a full page reload
    And The page shows at most 12 tiles and offers the pages "Previous" and "Next"

  Scenario: Listing the operatives of another faction
    Given A user opens the list of the operatives
    When The user selects another faction in the sidebar
    Then The page shows the operatives of the newly selected faction
