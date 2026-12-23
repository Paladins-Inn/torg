Feature: Create a publication and maintain storefront identifiers
  As an editor-in-chief
  I want to create publications and change their storefront identifiers
  So that the catalog can hold new products

  Scenario: Creating a publication
    Given An editor-in-chief opens the publications
    When The chief saves a valid publication
    Then It is created

  Scenario: Changing a storefront identifier
    Given A publication exists
    When The chief changes its identifier
    Then The ownership mapping uses the new identifier

  Scenario: Creating as a plain editor
    Given An editor without ROLE_CHIEF_EDITOR
    When The editor tries to create a publication
    Then The request is denied with status 403

  Scenario: Changing a storefront identifier as a plain editor
    Given An editor without ROLE_CHIEF_EDITOR may edit a publication
    When The editor changes its storefront identifier
    Then The save is denied with status 403 and nothing is saved
