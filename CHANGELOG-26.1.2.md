# Changelog for Minecraft 26.1.2
All notable changes to this project will be documented in this file.

<a name="26.1.2-1.8.7"></a>
## [26.1.2-1.8.7](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.8.6...26.1.2-1.8.7) - 2026-12-26 07:51:24


### Fixed
* Fix surpluses of crafted ingredients not being reused (#282)
* Fix crafting jobs losing dependencies when they are merged (#280)
* Make crafting job dependency order independent of hash codes (#288)

<a name="26.1.2-1.8.6"></a>
## [26.1.2-1.8.6](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.8.5...26.1.2-1.8.6) - 2026-12-24 11:06:59 +0100


### Fixed
* Fix recursive ingredient alternatives failing the whole crafting job (#279)
* Fix ingredients of unused alternatives being lost when preparing crafting jobs (#278)
* Fix split stacks in the ingredients buffer of crafting jobs (#276)
* Fix crafting jobs getting stuck on ingredients that parent and child jobs share (#275), Closes #274

<a name="26.1.2-1.8.5"></a>
## [26.1.2-1.8.5](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.8.4...26.1.2-1.8.5) - 2026-12-20 17:33:41 +0100


### Fixed
* Add Integrated Tunnels loaded check to generate command (#272)

<a name="26.1.2-1.8.4"></a>
## [26.1.2-1.8.4](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.8.3...26.1.2-1.8.4) - 2026-12-16 10:18:14 +0100


### Fixed
* Fix crafting interfaces not reloading when referenced variables return (#268), Closes #267

<a name="26.1.2-1.8.3"></a>
## [26.1.2-1.8.3](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.8.2...26.1.2-1.8.3) - 2026-12-13 14:28:03 +0100


### Fixed
* Fix crafting interface blocking mode being reset on chunk reload (#265)

<a name="26.1.2-1.8.2"></a>
## [26.1.2-1.8.2](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.8.1...26.1.2-1.8.2) - 2026-11-21 14:58:11 +0100


### Fixed
* Fix crafting jobs not detecting outputs after a network rebuild (#261), Closes #258

<a name="26.1.2-1.8.1"></a>
## [26.1.2-1.8.1](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.8.0...26.1.2-1.8.1) - 2026-10-31 13:44:13 +0100


### Changed
* Separate tickrate and reload configs of enumerated crafting interfaces (#256), Closes #253

### Fixed
* Fix non-blocking jobs losing running operations on insert failure (#254), Closes #252

<a name="26.1.2-1.8.0"></a>
## [26.1.2-1.8.0](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.7.1...26.1.2-1.8.0) - 2026-10-17 08:48:55 +0200


### Added
* Add translations through Crowdin (#242)
* Add operator aspect to crafting writer, Closes #76 (#245)

### Fixed
* Fix duplicate crafting job dependencies when interfaces re-register (#248)
* Don't reload attuned interfaces when target blocks updates (#250)
* Stop reporting invalid inputs for jobs that only wait for their interface (#246)
* Fix parallel crafting jobs all completing on a single produced output (#229)

<a name="26.1.2-1.7.1"></a>
## [26.1.2-1.7.1](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.7.0...26.1.2-1.7.1) - 2026-09-19 09:13:32 +0200


### Fixed
* Fix crash when opening the crafting interface on dedicated servers (#240)
  Closes CyclopsMC/IntegratedDynamics#1736

<a name="26.1.2-1.7.0"></a>
## [26.1.2-1.7.0](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.6.0...26.1.2-1.7.0) - 2026-09-11 21:55:54 +0200


### Added
* Add translations through Crowdin (#231)
* Add a list-based crafting interface (#227), Closes #10
* Report crafting jobs that are blocked by a full storage network (#233)
  Required for /CyclopsMC/IntegratedTerminals#224
* Expose the machine that a crafting interface targets (#225)
  Required for CyclopsMC/IntegratedTerminals#181

### Changed
* Clarify in the book that crafting results have to be inserted into the network (#234), Related to #213

### Fixed
* Fix item duplication on partial insertion into the network (#232)
  We now only re-insert the remainder when a storage partially accepts ingredients.
* Fix parallel crafting jobs all completing on a single produced output (26) (#230)
  This could cause random crafting job failures in highly parallel jobs.

<a name="26.1.2-1.6.0"></a>
## [26.1.2-1.6.0](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.5.0...26.1.2-1.6.0) - 2026-09-05 18:05:31 +0200


### Added
* Let the Attuned Crafting Interface enable and disable individual recipes (#221), Closes #162
* Additions for external mods:
  * Keep the initiator of crafting jobs that are distributed (#224), Required for CyclopsMC/IntegratedCrafting#175
  * Estimate a duration for recipes that are crafted instantly (#223), Required for CyclopsMC/IntegratedTerminals#145
  * Emit an event when a crafting job is completed (#222), Required for #175
  * Expose crafting job progress and measured recipe durations (#220), Required for CyclopsMC/IntegratedTerminals#145
* Performance improvements
  * Skip the crafting network lookup of an idle crafting interface
  * Resolve crafting job dependency edges without boxing
  * Classify the crafting job index by ingredient category
  * Stop aggregating network capacity on every recipe input evaluation
  * Look crafting table recipes up through the recipe cache

<a name="26.1.2-1.5.0"></a>
## [26.1.2-1.5.0](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.4.8...26.1.2-1.5.0) - 2026-08-24 21:16:22 +0200


### Added
* Add part offset support to crafting interfaces (#215), Closes #138, Closes #152

### Fixed
* Fix memory leak in per-level FakePlayer cache

<a name="26.1.2-1.4.8"></a>
## [26.1.2-1.4.8](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.4.7...26.1.2-1.4.8) - 2026-08-06 08:57:02 +0200


### Added
* Add translations through Crowdin (#209)

### Fixed
* Fix item dupe from replacing crafting interfaces with crafting buffers, Closes #212

<a name="26.1.2-1.4.7"></a>
## [26.1.2-1.4.7](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.4.6...26.1.2-1.4.7) - 2026-04-29 19:25:44 +0200


### Fixed
* Fix MissingIngredients incorrectly serializing ingredients

<a name="26.1.2-1.4.6"></a>
## [26.1.2-1.4.6](https://github.com/CyclopsMC/IntegratedCrafting/compare/26.1.2-1.4.5...26.1.2-1.4.6) - 2026-04-26 13:56:53 +0200


### Added
* Add translations through Crowdin (#196)

### Fixed
* Fix channel mixup in crafting interface settings
* Fix settings text colors being transparant

<a name="26.1.2-1.4.5"></a>
## [26.1.2-1.4.5] - 2026-04-23 20:21:57 +0200


Initial 26.1.2 release
