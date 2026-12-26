# Changelog for Minecraft 1.21.1
All notable changes to this project will be documented in this file.

<a name="1.21.1-1.8.6"></a>
## [1.21.1-1.8.6](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.8.5...1.21.1-1.8.6) - 2026-12-26 07:48:10


### Fixed
* Fix surpluses of crafted ingredients not being reused (#282)
* Fix crafting jobs losing dependencies when they are merged (#280)

<a name="1.21.1-1.8.5"></a>
## [1.21.1-1.8.5](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.8.4...1.21.1-1.8.5) - 2026-12-24 10:59:47 +0100


### Fixed
* Fix recursive ingredient alternatives failing the whole crafting job (#279)
* Fix ingredients of unused alternatives being lost when preparing crafting jobs (#278)
* Fix split stacks in the ingredients buffer of crafting jobs (#276)
* Fix crafting jobs getting stuck on ingredients that parent and child jobs share (#275), Closes #274

<a name="1.21.1-1.8.4"></a>
## [1.21.1-1.8.4](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.8.3...1.21.1-1.8.4) - 2026-12-20 17:24:29 +0100


### Fixed
* Add Integrated Tunnels loaded check to generate command (#272)

<a name="1.21.1-1.8.3"></a>
## [1.21.1-1.8.3](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.8.2...1.21.1-1.8.3) - 2026-12-16 10:12:26 +0100


### Fixed
* Fix crafting interfaces not reloading when referenced variables return (#268), Closes #267

<a name="1.21.1-1.8.2"></a>
## [1.21.1-1.8.2](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.8.1...1.21.1-1.8.2) - 2026-11-21 14:49:28 +0100


### Fixed
* Fix crafting jobs not detecting outputs after a network rebuild (#261), Closes #258

<a name="1.21.1-1.8.1"></a>
## [1.21.1-1.8.1](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.8.0...1.21.1-1.8.1) - 2026-10-31 13:31:49 +0100


### Changed
* Separate tickrate and reload configs of enumerated crafting interfaces (#256), Closes #253

### Fixed
* Fix non-blocking jobs losing running operations on insert failure (#254), Closes #252

<a name="1.21.1-1.8.0"></a>
## [1.21.1-1.8.0](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.7.2...1.21.1-1.8.0) - 2026-10-17 08:43:44 +0200


### Added
* Add operator aspect to crafting writer, Closes #76 (#245)

### Fixed
* Fix duplicate crafting job dependencies when interfaces re-register (#248)
* Don't reload attuned interfaces when target blocks updates (#250)
* Stop reporting invalid inputs for jobs that only wait for their interface (#246)
* Fix parallel crafting jobs all completing on a single produced output (#229)

<a name="1.21.1-1.7.2"></a>
## [1.21.1-1.7.2](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.7.1...1.21.1-1.7.2) - 2026-09-19 09:08:27 +0200


### Fixed
* Fix crash when opening the crafting interface on dedicated servers (#240)
  Closes CyclopsMC/IntegratedDynamics#1736

<a name="1.21.1-1.7.1"></a>
## [1.21.1-1.7.1](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.7.0...1.21.1-1.7.1) - 2026-09-11 21:49:52 +0200


### Fixed
* Fix minimum CyclopsCore and Integrated Dynamics versions not being set

<a name="1.21.1-1.7.0"></a>
## [1.21.1-1.7.0](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.6.0...1.21.1-1.7.0) - 2026-09-11 21:46:00 +0200


### Added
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
* Fix parallel crafting jobs all completing on a single produced output (#226)
  This could cause random crafting job failures in highly parallel jobs.

<a name="1.21.1-1.6.0"></a>
## [1.21.1-1.6.0](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.5.0...1.21.1-1.6.0) - 2026-09-05 16:54:39 +0200


### Added
* Let the Attuned Crafting Interface enable and disable individual recipes (#221), Closes #162
* Internal additions for other mods:
  * Keep the initiator of crafting jobs that are distributed (#224), Required for CyclopsMC/IntegratedCrafting#175
  * Emit an event when a crafting job is completed (#222), Required for #175
  * Estimate a duration for recipes that are crafted instantly (#223), Required for CyclopsMC/IntegratedTerminals#145
  * Expose crafting job progress and measured recipe durations (#220), Required for CyclopsMC/IntegratedTerminals#145
* Performance improvements:
  * Skip the crafting network lookup of an idle crafting interface
  * Resolve crafting job dependency edges without boxing
  * Classify the crafting job index by ingredient category
  * Stop aggregating network capacity on every recipe input evaluation
  * Look crafting table recipes up through the recipe cache

<a name="1.21.1-1.5.0"></a>
## [1.21.1-1.5.0](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.4.7...1.21.1-1.5.0) - 2026-08-24 21:07:04 +0200


### Added
* Add part offset support to crafting interfaces (#215), Closes #138, Closes #152

### Fixed
* Fix memory leak in per-level FakePlayer cache

<a name="1.21.1-1.4.7"></a>
## [1.21.1-1.4.7](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.4.6...1.21.1-1.4.7) - 2026-08-06 08:56:03 +0200


### Fixed
* Fix item dupe from replacing crafting interfaces with crafting buffers, Closes #212

<a name="1.21.1-1.4.6"></a>
## [1.21.1-1.4.6](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.4.5...1.21.1-1.4.6) - 2026-04-26 13:55:40 +0200


### Fixed
* Fix channel mixup in crafting interface settings

<a name="1.21.1-1.4.5"></a>
## [1.21.1-1.4.5](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.4.4...1.21.1-1.4.5) - 2026-03-09 16:17:51 +0100


### Added
* Add translations through Crowdin (#181)

### Fixed
* Fix the reusable ingredients in chains of recipes blocking each other (#187)
  If the same reusable ingredient would be used within a chain of dependent
  recipes, the ingredient could be used in a dependent recipe, thereby blocking
  the dependency recipe.
  This change ensures that dependency-less recipes first get to use the reusable ingredients.
  Closes #182
* Fix craft_planks.json: use "items" instead of "item" for MC 1.21 item predicate format
* Fix insert_recipe_planks advancement condition

<a name="1.21.1-1.4.4"></a>
## [1.21.1-1.4.4](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.4.3...1.21.1-1.4.4) - 2026-02-12 16:49:31 +0100


### Fixed
* Fix crash on invalid Stone Cutter recipes, Closes #178

<a name="1.21.1-1.4.3"></a>
## [1.21.1-1.4.3](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.4.2...1.21.1-1.4.3) - 2026-02-01 14:24:27 +0100


### Added
* Add translations through Crowdin (#174)

### Fixed
* Fix crash due to incorrect Lists import, Closes #176

<a name="1.21.1-1.4.2"></a>
## [1.21.1-1.4.2](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.4.1...1.21.1-1.4.2) - 2026-01-17 14:17:21 +0100


### Added
* Add translations through Crowdin (#171)

### Fixed
* Fix formatting of some exception messages (#173)
* Fix grammar typo in lang (#172)

<a name="1.21.1-1.4.1"></a>
## [1.21.1-1.4.1](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.4.0...1.21.1-1.4.1) - 2026-01-02 10:56:30 +0100


### Added
* Add translations through Crowdin (#165)

### Fixed
* Fix crafting storage not dropping when breaking crafting interfaces
* Fix crafting job completion when using importers, Closes #170

<a name="1.21.1-1.4.0"></a>
## [1.21.1-1.4.0](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.3.4...1.21.1-1.4.0) - 2025-12-31 14:44:30 +0100


### Changed
* Add dedicated storage per crafting job

When a crafting job is started, ingredients are immediately moved from
general storage to the new storage buffers per crafting job. This avoids
issues where ingredients can be consumed elsewhere (e.g. exporters or
other crafting jobs) before it is used by the crafting job.

This also improves overall performance, as it is not necessary to run synchronous observers anymore.

Closes #112

<a name="1.21.1-1.3.4"></a>
## [1.21.1-1.3.4](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.3.3...1.21.1-1.3.4) - 2025-11-21 19:52:19 +0100


### Added
* Add translations through Crowdin (#159)

### Changed
* Use classified ingredient maps to optimize recipe index, Closes #160

<a name="1.21.1-1.3.3"></a>
## [1.21.1-1.3.3](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.3.2...1.21.1-1.3.3) - 2025-11-11 15:35:08 +0100


### Fixed
* Fix incompatibility with Visual Workbench, Closes #163
* Fix crash when crafting job is null, Closes #161

<a name="1.21.1-1.3.2"></a>
## [1.21.1-1.3.2](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.3.1...1.21.1-1.3.2) - 2025-10-17 15:17:42 +0200


### Added
* Add translations through Crowdin (#155)

### Changed
* Avoid unnecessary recipe re-indexing for attuned crafting interfaces
  Related to CyclopsMC/IntegratedCrafting#156

### Fixed
* Fix grammar in infobook (#154)

<a name="1.21.1-1.3.1"></a>
## [1.21.1-1.3.1](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.3.0...1.21.1-1.3.1) - 2025-10-11 13:24:42 +0200


### Fixed
* Fix missing infobook index tag for attuned crafting interface

<a name="1.21.1-1.3.0"></a>
## [1.21.1-1.3.0](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.2.3...1.21.1-1.3.0) - 2025-10-07 17:32:46 +0200


### Added
* Add Attuned Crafting Interface: Handles crafting for all recipes exposed by the target machine.

### Fixed
* Fix recursive recipes failing complete plan calculation

<a name="1.21.1-1.2.3"></a>
## [1.21.1-1.2.3](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.2.2...1.21.1-1.2.3) - 2025-07-29 17:19:54 +0200


### Added
* Add translations through Crowdin (#148)
* Add PT_BR localization (#147)

### Fixed
* Fix autocraft crash when recipe does not fit in 2x2, Closes #149
* Fix some spelling and grammar typos in lang (#145)

<a name="1.21.1-1.2.2"></a>
## [1.21.1-1.2.2](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.2.1...1.21.1-1.2.2) - 2025-05-31 21:36:01 +0200


### Fixed
* Fix aspect icons in Network Reader not loading

<a name="1.21.1-1.2.1"></a>
## [1.21.1-1.2.1](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.2.0...1.21.1-1.2.1) - 2025-05-25 07:02:10 +0200


### Fixed
* Fix cursor centering on gui switching, Closes CyclopsMC/IntegratedDynamics#1514

<a name="1.21.1-1.2.0"></a>
## [1.21.1-1.2.0](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.1.16...1.21.1-1.2.0) - 2025-05-10 09:01:12 +0200


### Added
* Add smithing table and stonecutter support, Closes #118

<a name="1.21.1-1.1.16"></a>
## [1.21.1-1.1.16](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.1.15...1.21.1-1.1.16) - 2025-02-15 10:20:55 +0100


### Fixed
* Fix broken advancement icons

<a name="1.21.1-1.1.15"></a>
## [1.21.1-1.1.15](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.1.14...1.21.1-1.1.15) - 2025-02-10 16:29:37 +0100


### Fixed
* Fix over-estimation of storage contents when calculating jobs

This could occur when an ingredient could be partially extracted from
storage and partially had to be autocrafted via a sub-job.
The simulated extraction memory was being set to an amount that was too
low, which caused the algorithm to incorrectly think there was more to
extract.
The flaw in reasoning before this commit was that the simulation
extraction memory would only increment. But this is false, since it will
decrement when sub-jobs are calculated, and this decrement was not taken
into account.

Closes #125

<a name="1.21.1-1.1.14"></a>
## [1.21.1-1.1.14](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.1.13...1.21.1-1.1.14) - 2025-02-08 16:19:03 +0100


### Added
* Add tr_tr translations

### Fixed
* Fix rare crash when finalizing crafting jobs, Closes #133

<a name="1.21.1-1.1.13"></a>
## [1.21.1-1.1.13](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.1.12...1.21.1-1.1.13) - 2024-11-22 07:13:55 +0100


### Fixed
* Fix unable to clear part IDs, Closes CyclopsMC/IntegratedTunnels#309

<a name="1.21.1-1.1.12"></a>
## [1.21.1-1.1.12](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.1.11...1.21.1-1.1.12) - 2024-11-10 13:52:25 +0100


### Fixed
* Fix crash when recipe does not fit in 3x3 nor 2x2 grid, Closes #117

<a name="1.21.1-1.1.11"></a>
## [1.21.1-1.1.11](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.1.10...1.21.1-1.1.11) - 2024-10-26 15:52:42 +0200


### Fixed
* Allow multi-output recipes to be reused across jobs
  Even if not all outputs of such recipes are used in one sub-job,
  they can still be used by other sub-jobs.
  Previously, such cases would trigger multiple invocations of these
  recipes, while fewer would be sufficient.
  Closes CyclopsMC/IntegratedTerminals#131

<a name="1.21.1-1.1.10"></a>
## [1.21.1-1.1.10](https://github.com/CyclopsMC/IntegratedCrafting/compare/1.21.1-1.1.9...1.21.1-1.1.10) - 2024-08-21 17:39:36 +0200


### Fixed
* Fix dynamic recipes in crafting interfaces broken after reload
  Related to CyclopsMC/IntegratedCrafting#110
* Refer to NeoForge's updateJSONURL instead of Forge's

<a name="1.21.1-1.1.9"></a>
## [1.21.1-1.1.9] - 2024-08-09 21:09:32 +0200


### Changed
* Update to updated CommonCapabilities API
  Required for CyclopsMC/IntegratedDynamics#1375
