Feature: Showing the system information
  As a visitor of the application
  I want to see the system information of the administrators on every page
  So that I learn about events such as maintenance windows

  Scenario: Showing the current message within its time window
    Given the current system information has a text in English and in German
    And its time window contains the present
    When a visitor opens any page in German
    Then a fixed bar above the content shows the German text
    And the bar is a region with the accessible name "Systeminformation"

  Scenario: Showing the default language when the language of the visitor has no text
    Given the current system information has a text in English only
    And its time window contains the present
    When a visitor opens any page in French
    Then the bar shows the English text

  Scenario: Showing the bar to anonymous visitors
    Given the current system information is shown now
    When a visitor without a login opens the home page
    Then the bar shows the text of the current message

  Scenario: Hiding the bar outside the time window
    Given the current system information starts tomorrow
    When a visitor opens any page
    Then the page shows no bar of the system information
    And the bar appears at 00:00 on the first day of the window in the time zone of the administrator

  Scenario: Hiding the bar without a current message
    Given there is no current system information
    When a visitor opens any page
    Then the page shows no bar of the system information

  Scenario: Removing HTML from the text
    Given the text of the current system information contains a script element
    When a visitor opens any page
    Then the bar shows the Markdown of the text without the script element
