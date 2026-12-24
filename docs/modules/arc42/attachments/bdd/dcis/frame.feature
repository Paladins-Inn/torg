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
    When the user follows the text "Signed in as" with the user name in the sidebar
    Then the own user profile opens

  Scenario: Opening the list of the user profiles from the sidebar
    Given a visitor opens a page of the DCIS
    Then the sidebar has one entry for the user profiles, without sub-entries
    And the entry opens the list of the user profiles

  Scenario: Finding the faction selection in the sidebar
    Given a visitor opens a page of the DCIS
    Then the faction selection stands above the login, the logout, and the text "Signed in as"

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
