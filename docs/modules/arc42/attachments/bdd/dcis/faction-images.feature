Feature: Images of a faction
  As a visitor
  I want to see the logo, the favicon, and the symbol image of a faction
  So that the DCIS shows the identity of the faction

  Scenario: The logo and the favicon of the selected faction
    Given a visitor has selected a faction
    When the faction has a logo or a favicon
    Then the brand shows the logo of the faction instead of the logo of its cosm
    And the browser tab shows the favicon of the faction instead of the logo of its cosm
    And a new image gets a new URL, so the browser shows the new favicon at once

  Scenario: A faction without logo or favicon
    Given a visitor has selected a faction
    When the faction has no logo or no favicon
    Then the brand and the browser tab show the logo of the cosm of the faction instead

  Scenario: Image references in articles
    Given an article contains the image reference "![Symbol](faction:symbol)", "![Symbol](faction:<slug>:symbol)", "![Logo](faction:<slug>:logo)", or "![Map](image:<uuid>)"
    When a visitor opens the article
    Then the article shows the symbol image of the selected faction, the image of the named faction, or the uploaded image
    And an image without alternative text in the article gets the stored alternative text of the image

  Scenario: An image reference that cannot be resolved
    Given an article contains an image reference to an unknown faction, a faction without that image, an unknown image, or an image on another website
    When a visitor opens the article
    Then the article shows the alternative text instead of the image and no broken image
