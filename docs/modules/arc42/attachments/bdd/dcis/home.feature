Feature: Home page of the DCIS
  As a visitor of the DCIS
  I want to see the bulletin board of the faction on the home page
  So that I can find active notes to operatives and briefings with open places

  Scenario: Opening the home page without a login
    Given a visitor is not logged in
    When the visitor opens the home page
    Then the page shows the article "home" if it exists
    And the page shows the active notes to operatives of the selected faction as teasers
    And the page shows the briefings with open places of the selected faction as teasers
    And the page asks the visitor to log in

  Scenario: Opening the home page without the article
    Given the article "home" does not exist
    When a visitor opens the home page
    Then the page shows the bulletin board without the article

  Scenario: Hiding the location from visitors that are not signed in
    Given a visitor is not logged in
    When the visitor opens the home page
    Then the teasers of briefings show no location
    And the teasers carry no internal field

  Scenario: Showing the location to signed-in visitors
    Given a user is logged in
    When the user opens the home page
    Then the teasers of briefings show the location

  Scenario: Following a teaser without a login
    Given a visitor is not logged in
    When the visitor follows the link of a teaser
    Then the visitor is led to the home page with the notification that a login is needed
    And the notification offers a login button

  Scenario: Returning to the requested page after the login
    Given a visitor followed the link of a teaser and was led to the home page
    When the visitor logs in with the button of the notification
    Then the requested page opens

  Scenario: Switching the faction of the bulletin board
    Given a visitor opens the home page
    When the visitor selects another faction in the sidebar
    Then the bulletin board shows the notes and briefings of that faction

  Scenario: Switching between the list and the calendar
    Given a visitor opens the home page
    When the visitor chooses the calendar
    Then the briefings with open places appear in the calendar of the current month
    And the calendar starts at the current date

  Scenario Outline: Opening a page that needs a login
    Given a visitor is not logged in
    When the visitor opens <page>
    Then the visitor is led to the home page with the notification that a login is needed

    Examples:
      | page                    |
      | a briefing              |
      | the list of briefings   |
      | a note to operatives    |
      | an unknown path         |

  Scenario: Opening an object that does not exist
    Given a user is logged in
    When the user opens an object or a page that does not exist, or one that the user may not see
    Then the user is led to the home page with the notification that the page does not exist

  Scenario: Opening an unknown article
    Given a user is logged in
    When the user opens an article that does not exist
    Then the user is led to the home page with the notification that the page does not exist

  Scenario: Loading a page that needs a login with HTMX
    Given a visitor is not logged in
    When a fragment of a page that needs a login is requested with HTMX
    Then the browser loads the home page with the notification

  Scenario: Keeping the answers of the REST API
    Given a request to the REST API, a static resource, or the actuator
    When the request needs a login or names a missing object
    Then the answer is 401 or 404 and not a redirect

  Scenario: Reading a notification with an unknown code
    Given a visitor opens the home page with an unknown notice code
    Then the page shows no notification
