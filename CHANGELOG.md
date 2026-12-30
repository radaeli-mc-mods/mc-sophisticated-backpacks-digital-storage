# Changelog

## [0.13.0-beta.2] - 2026-12-30

### Fixed

- Fixed the game freezing when opening the Remote Terminal on narrow screens on NeoForge 26.1.2 and 26.3.
- Fixed the backpack background staying in place when the Remote Terminal moves the backpack on Forge 1.20.1 and NeoForge 1.21.1.

## [0.13.0-beta.1] - 2026-12-28

### Added

- Added a NeoForge 26.3 version with every remote upgrade for Applied Energistics 2, Tom's Simple Storage, and Integrated Dynamics networks; Refined Storage and SCC are not available on 26.3.

## [0.12.0-beta.1] - 2026-12-16

### Added

- Added optional AE Infinity Booster and RS Infinity Booster support - With a card in use on the linked network, remote upgrades reach it at any distance (Infinity Card, same dimension) or from any dimension (Dimension Card).
- Added Refined Storage fluid and energy upgrade reach on Forge 1.20.1 through wireless transmitters in the player's dimension, like item upgrades.

## [0.11.0-beta.1] - 2026-12-14

### Added

- Added the Remote Battery Upgrade - Charge FE items in your equipment, inventory, or backpack using energy from the linked network (including Applied Flux and Refined Types stored energy) or the backpack's native battery.

## [0.10.0] - 2026-12-09

### Added

- Added the Remote Terminal Upgrade - Browse the linked network's items from the backpack and move them with configurable Shift+click.

## [0.9.0] - 2026-12-04

### Added

- Added the Remote Auto-Smelting Upgrade - Smelt backpack items using fuel from the backpack or linked network and send the results to either one.

## [0.8.0] - 2026-12-02

### Added

- Added the XP Pump Upgrade - Store and retrieve player XP as fluid using the linked network or backpack tank, and repair Mending items.

## [0.7.0] - 2026-11-22

### Changed

- Polished Integrated Dynamics support for remote upgrades on all loaders.

### Added

- Added the Integrated Dynamics backpack variant missing on 1.20.1 and 26.2.1.

## [0.7.0-beta.2] - 2026-11-22

### Added

- Added initial Integrated Dynamics support for remote upgrades on NeoForge 26.1.2.

### Fixed

- Remote Crafting upgrade sometimes does not complete the Recipe.

## [0.7.0-beta.1] - 2026-11-21

### Added

- Added initial Integrated Dynamics support for remote upgrades on NeoForge 1.21.1 and Forge 1.20.1.

## [0.6.0] - 2026-11-13

### Added

- Added JEI integration for the Remote Crafting Upgrade. The `+` button in the upgrade tab now pulls items from the linked network when available.
- Added backpack color variants, one for each supported network: AE2, Refined Storage, Tom's Simple Storage and SCC. Craft a backpack with the network's marker item to recolor it; the contents are kept.

### Changed

- Stabilized support for Minecraft 26.1.2.

### Fixed

- Fixed the linking animations on 26.1.2.

## [0.6.0-beta.1] - 2026-11-12

### Added

- Added NeoForge support for Minecraft 26.1.2.

### Changed

- Migrated the project to a multiloader codebase.

### Known issues

- Linking animations on 26.1.2 are not working properly

## [0.5.0] - 2026-11-08

### Added

- Added Remote Crafting, which fills empty crafting slots with ingredients from your backpack and linked network for a recipe you choose.

## [0.4.1] - 2026-11-01

### Fixed

- Fixed startup crashes on Forge 1.20.1, including installations with only the required mods.

## [0.4.0] - 2026-10-31

### Changed

- Updated remote upgrade visuals with network-colored icons and a brief linking animation.

## [0.3.0] - 2026-10-30

### Added

- Added Super Cool Calculator 1.5.3 support for remote upgrades on NeoForge 1.21.1.

### Fixed

- Fixed Stored Content filters in Pickup and Magnet to match each destination independently.
- Fixed upgrade filter settings being lost after synchronization.
- Restored missing filter button icons.
- Fixed source priority buttons to update immediately.
- Restored the allowlist and blocklist selector in the Remote Feeding Upgrade.

## [0.2.0] - 2026-10-15

### Added

- Forge support for Minecraft 1.20.1, including all eight remote storage upgrades.

### Changed

- Remote Refill and Remote Alchemy now uses the native Sophisticated filter grid.

## [0.1.0] - 2026-10-12

### Added

- Remote Deposit, Restock, Pickup, Magnet, Refill, Feeding, Alchemy, and Pump upgrades for Sophisticated Backpacks.
- Universal item upgrades that link to Applied Energistics 2, Refined Storage, or Tom's Simple Storage, respecting each network's range and access rules.
- Configurable filters and network or backpack priority for collection, replenishment, consumption, and fluid transfers.
- Remote fluid transfers with AE2 and Refined Storage, including containers, nearby tanks, and world fluids.
- Crafting an upgrade by itself removes its network link while keeping its settings.
- A dedicated creative tab, custom upgrade textures, and English and Brazilian Portuguese translations.
