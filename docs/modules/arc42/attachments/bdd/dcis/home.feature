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
    Then the visitor is led to the home page with the toast that a login is needed
    And the toast offers a login button

  Scenario: Returning to the requested page after the login
    Given a visitor followed the link of a teaser and was led to the home page
    When the visitor logs in with the button of the toast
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
    Then the visitor is led to the home page with the toast that a login is needed

    Examples:
      | page                    |
      | a briefing              |
      | the list of briefings   |
      | a note to operatives    |
      | an unknown path         |

  Scenario: Opening an object that does not exist from another page
    Given a user is logged in
    And the user is on a page of the DCIS
    When the user follows a link to an object or a page that does not exist, or to one that the user may not see
    Then the user is led back to the page of the link
    And that page shows the toast that the page does not exist

  Scenario: Opening an object that does not exist without a last page
    Given a user is logged in
    When the user opens an object or a page that does not exist directly, for example from a bookmark
    Then the user is led to the home page with the toast that the page does not exist

  Scenario: Opening an unknown article
    Given a user is logged in
    And the user is on a page of the DCIS
    When the user follows a link to an article that does not exist
    Then the user is led back to the page of the link with the toast that the page does not exist

  Scenario: Hiding whether an object exists
    Given a user is logged in
    And the user is on a page of the DCIS
    When the user opens an object that does not exist and an object that the user may not see
    Then both requests lead to the same page with the same toast

  Scenario: Never leaving the DCIS for a missing page
    Given a request for a page that does not exist
    When the request names a page of another site, a page outside the DCIS, a resource, or the missing page itself as
      the page it came from
    Then the user is led to the home page with the toast that the page does not exist

  Scenario: Reloading the page of a toast
    Given a page shows a toast after a redirect
    When the user reloads the page
    Then the page shows the toast no more

  Scenario: Loading a page that needs a login with HTMX
    Given a visitor is not logged in
    When a fragment of a page that needs a login is requested with HTMX
    Then the browser loads the home page with the toast

  Scenario: Loading a fragment that does not exist with HTMX
    Given a user is logged in
    When a fragment of an object that does not exist, or that the user may not see, is requested with HTMX
    Then the user stays on the page
    And the page shows the toast that the page does not exist
    And the place that the fragment would fill, or else the element of the request, shows an error mark with an icon
      and a text

  Scenario: Failing to log in
    Given a visitor started the login at the single sign-on
    When the login fails or the visitor cancels it
    Then the visitor is led to the home page with the warning toast that the login did not succeed
    And the toast offers the login again
    And the page shows no text of the error

  Scenario: Closing a toast
    Given a page shows a toast
    Then an information toast closes itself after six seconds
    And a toast with an action, such as the login, stays until the visitor closes it
    And a warning toast stays until the visitor closes it
    And the visitor closes every toast with its close button
    And the toast takes no keyboard focus
    And the focus moves to the main content when the visitor closes a toast that has the focus

  Scenario: Failing to update a part of a page
    Given a page updates a part of itself without a new page
    When the request fails with a server error, a network error, or another client error
    Then the page stays and shows the warning toast that the request did not succeed
    And an error mark with an icon and a text marks the part that was not updated

  Scenario: Keeping the answers of the REST API
    Given a request to the REST API, a static resource, or the actuator
    When the request needs a login or names a missing object
    Then the answer is 401 or 404 and not a redirect

  Scenario: Reading a notification with an unknown code
    Given a visitor opens the home page with an unknown notice code
    Then the page shows no toast
