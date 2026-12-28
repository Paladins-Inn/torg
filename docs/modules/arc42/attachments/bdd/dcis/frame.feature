Feature: Frame of the DCIS pages
  As a user of the DCIS
  I want the same sidebar, notifications, and status messages on every page
  So that I can find my way and notice every message, also with a screen reader

  Scenario: Switching the language with the flags
    Given a visitor opens a page of the DCIS
    When the visitor follows a flag of the language bar in the sidebar
    Then the same page opens in that language with the same query
    And the flag of the current language is marked as current
    And every flag names its language in that language itself
    And the language bar works without JavaScript

  Scenario: Opening the own user profile from the sidebar
    Given a user is logged in
    When the user follows the button with the name of the user profile in the sidebar
    Then the own user profile opens

  Scenario: Seeing a new name on the button of the own user profile
    Given a user is logged in
    When the user changes the name in the own user profile
    Then the next page shows the new name on the button

  Scenario: Finding the bell next to the button of the own user profile
    Given a user is logged in
    Then the bell stands directly at the right of the button with the name
    And both together are as wide as the logout button
    And the top bar has a bell as well on a small screen

  Scenario: Reading the last notifications
    Given a user is logged in
    And pages of the current tab showed notifications
    When the user opens the bell
    Then the bell lists the last 20 notifications, the newest first
    And the number of unread notifications disappears
    And the user empties the list with "Clear"

  Scenario: Leaving no notifications behind after the logout
    Given a user is logged in
    And the bell lists a notification
    When the user logs out
    Then no page shows a bell
    And the notifications of the tab are deleted

  Scenario: Opening the list of the user profiles from the sidebar
    Given a visitor opens a page of the DCIS
    Then the sidebar has one entry for the user profiles, without sub-entries
    And the entry opens the list of the user profiles

  Scenario: Finding the faction selection in the sidebar
    Given a visitor opens a page of the DCIS
    Then the faction selection stands above the login, the button of the own user profile, and the logout

  Scenario: Hearing the result of a list that changed in place
    Given a user filters, pages, or switches a list that changes in place
    When the new entries are shown
    Then a screen reader announces the number of the found entries once
    And the page announces nothing when it is loaded

  Scenario: Hearing a toast once
    Given a page shows a toast
    Then a screen reader announces the title and the text of the toast once
    And the toast takes no keyboard focus

  Scenario: Showing an information toast in the brand colour
    Given a page shows an information toast
    Then the toast has the dark brand colour of the sidebar with light text

  Scenario: Following the tile of a deleted entry that the user may not open
    Given a user is logged in as a commander
    And the user is not an orga, judge, or admin
    And the list of the user shows a deleted briefing, debrief, or report of the user
    When the user follows the tile of the deleted entry
    Then the detail page is not loaded and the list stays
    And the page shows the toast that the page does not exist
    And the tile shows an error mark with an icon and a text

  Scenario Outline: Seeing the result of a successful action
    Given a user is logged in
    When the user successfully <action>
    Then the next page shows one success toast that says what happened, for example "The briefing is saved."
    And the toast names no object
    And the list behind the bell has an entry with the same text
    And a reload of the page and the back button show no second toast

    Examples:
      | action                                                                      |
      | saves the form of an operative, a mission, a briefing, or a debrief         |
      | saves the form of a report, a note to operatives, or a faction              |
      | saves the form of a decision point or an arbitration                        |
      | deletes or restores one of these objects                                    |
      | registers, adds, confirms, declines, or unregisters an operative            |
      | rates a decision point or changes the XP balance or the images of a faction |

  Scenario: Seeing that a history entry is added
    Given a user is logged in and may add an entry to the history of an object
    When the user adds an entry
    Then the history shows the new entry without loading the page again
    And the page shows one success toast

  Scenario: Seeing the result of an action without JavaScript
    Given the browser of the user runs no JavaScript
    When the user successfully saves a form
    Then the next page shows the message
