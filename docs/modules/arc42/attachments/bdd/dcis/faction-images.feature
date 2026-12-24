Feature: Images of a faction
  As an orga or admin
  I want to give a faction a logo, a favicon, and a symbol image
  So that the DCIS shows the identity of the faction

  Scenario Outline: Uploading the images of a faction
    Given a user is logged in as <role>
    And the faction exists
    When the user uploads a logo, a favicon, or a symbol image with an alternative text on the image page of the faction
    Then the images are stored in the image function of the DCIS
    And the detail page of the faction shows each image with its alternative text
    And one history entry records the change

    Examples:
      | role  |
      | orga  |
      | admin |

  Scenario: Importing an image from another website
    Given a user is logged in as an orga or admin
    When the user gives the https URL of an image on a public server of another website
    Then the DCIS downloads the image once and stores a copy
    And the DCIS keeps the URL without user information, query, and fragment as the source and shows it as text to orga and admin only
    And no visitor's browser ever loads the image from the other website

  Scenario: Importing an image from an address that is not public
    Given a user is logged in as an orga or admin
    When the user gives a URL that is no https URL, or whose server or redirect target has a private, loopback, link-local, multicast, or cluster address
    Then the DCIS contacts no server at that address
    And the image page shows the error at the image and keeps the input

  Scenario: An image that breaks the rules of the image function
    Given a user is logged in as an orga or admin
    When the user uploads or imports a file that is no PNG, JPEG, or WebP image, is larger than the size limit, or is a favicon that is no square PNG image
    Then the image page shows the error at the image and keeps the input
    And the images of the faction remain unchanged

  Scenario: Changing the images without permission
    Given a user is logged in
    And the user is neither an orga nor an admin
    When the user attempts to open the image page of a faction or to change its images
    Then the user receives the page "Access denied" and the images remain unchanged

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
