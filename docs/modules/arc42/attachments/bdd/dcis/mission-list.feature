Feature: Listing missions
  As a user of the system
  I want to list official missions
  So that I can find planned campaign operations

  Scenario: Listing missions anonymously
    Given a user is not logged in
    When the user requests the mission list
    Then the list shows only the published active missions of the faction selected in the sidebar
    And the page offers no create button and no filter for deleted missions

  Scenario: Listing missions when logged in without a management role
    Given a user is logged in
    And the user is neither an orga, a judge, nor an admin
    When the user requests the mission list
    Then the list contains only the published active missions of the faction selected in the sidebar
    And the page offers no create button and no filter for deleted missions

  Scenario: Listing missions as an orga, judge, or admin
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user requests the mission list
    Then the list contains all active missions of the selected faction, published or not
    And the page offers the filter for deleted missions
    And only an orga or admin sees the create button

  Scenario: Listing deleted missions
    Given a user is logged in
    And the user is an orga, judge, or admin
    When the user requests the mission list including deleted entries
    Then the list includes active and deleted missions, published or not
    And each deleted mission offers a restore button

  Scenario: Viewing the mission list as tiles
    Given a user is logged in or not logged in
    When the user requests the mission list
    Then the list shows each mission that the user may see as a tile
    And each tile links to the detail page of the mission
    And no tile offers an edit action
    And the edit actions are on the detail page, for an orga, judge, or admin only
