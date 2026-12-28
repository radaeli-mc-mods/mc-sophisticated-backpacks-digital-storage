# Upgrade catalog

All twelve upgrades use the same item-linking system and can connect to AE2, Refined Storage, Tom's Simple Storage, or Integrated Dynamics with Integrated Tunnels on Forge 1.20.1 and NeoForge 1.21.1/26.1.2. NeoForge 26.3 supports AE2, Tom's Simple Storage, and Integrated Dynamics. SCC 1.5.3+ is supported on NeoForge 1.21.1; use SCC 1.6.5 on NeoForge 26.1.2.

| Icon | Upgrade | Function |
| --- | --- | --- |
| <img src="https://raw.githubusercontent.com/radaelilucca/mc-sophisticated-backpacks-digital-storage/main/docs/gallery/upgrades/remote_deposit_upgrade.png" alt="Remote Deposit" width="32"> | Remote Deposit | Use the tab button to deposit filtered backpack items into the linked network. |
| <img src="https://raw.githubusercontent.com/radaelilucca/mc-sophisticated-backpacks-digital-storage/main/docs/gallery/upgrades/remote_restock_upgrade.png" alt="Remote Restock" width="32"> | Remote Restock | Use the tab button to retrieve filtered network items into the backpack. |
| <img src="https://raw.githubusercontent.com/radaelilucca/mc-sophisticated-backpacks-digital-storage/main/docs/gallery/upgrades/remote_pickup_upgrade.png" alt="Remote Pickup" width="32"> | Remote Pickup | Route newly collected, matching items to the backpack or network. |
| <img src="https://raw.githubusercontent.com/radaelilucca/mc-sophisticated-backpacks-digital-storage/main/docs/gallery/upgrades/remote_magnet_upgrade.png" alt="Remote Magnet" width="32"> | Remote Magnet | Collect nearby matching item drops and route them to the backpack or network. |
| <img src="https://raw.githubusercontent.com/radaelilucca/mc-sophisticated-backpacks-digital-storage/main/docs/gallery/upgrades/remote_refill_upgrade.png" alt="Remote Refill" width="32"> | Remote Refill | Replenish configured player inventory slots from the backpack or network. |
| <img src="https://raw.githubusercontent.com/radaelilucca/mc-sophisticated-backpacks-digital-storage/main/docs/gallery/upgrades/remote_feeding_upgrade.png" alt="Remote Feeding" width="32"> | Remote Feeding | Feed the player carrying the backpack with configured food when hunger or injury conditions are met. |
| <img src="https://raw.githubusercontent.com/radaelilucca/mc-sophisticated-backpacks-digital-storage/main/docs/gallery/upgrades/remote_alchemy_upgrade.png" alt="Remote Alchemy" width="32"> | Remote Alchemy | Automatically use configured consumables when each filter slot's condition is met. |
| <img src="https://raw.githubusercontent.com/radaelilucca/mc-sophisticated-backpacks-digital-storage/main/docs/gallery/upgrades/remote_pump_upgrade.png" alt="Remote Pump" width="32"> | Remote Pump | Transfer filtered fluids between the backpack tank or network and containers, nearby fluid handlers, or world fluids. Tom's Simple Storage is item-only. |
| <img src="https://raw.githubusercontent.com/radaelilucca/mc-sophisticated-backpacks-digital-storage/main/docs/gallery/upgrades/remote_xp_pump_upgrade.png" alt="Remote XP Pump" width="32"> | Remote XP Pump | Store and retrieve player XP as fluid using the linked network or backpack tank, and repair Mending items. Tom's Simple Storage does not support fluid transfers. |
| <img src="https://raw.githubusercontent.com/radaelilucca/mc-sophisticated-backpacks-digital-storage/main/docs/gallery/upgrades/remote_battery_upgrade.png" alt="Remote Battery" width="32"> | Remote Battery | Charge FE items in your hands, armor, inventory or backpack with energy from the linked network or the backpack's Battery Upgrade. Tom's Simple Storage does not support energy. |
| <img src="https://raw.githubusercontent.com/radaelilucca/mc-sophisticated-backpacks-digital-storage/main/docs/gallery/upgrades/remote_auto_smelting_upgrade.png" alt="Remote Auto-Smelting" width="32"> | Remote Auto-Smelting | Smelt items from the backpack, fetch fuel from the backpack or network, and send the results to either one. |

| <img src="https://raw.githubusercontent.com/radaelilucca/mc-sophisticated-backpacks-digital-storage/main/docs/gallery/upgrades/remote_crafting_upgrade.png" alt="Remote Crafting" width="32"> | Remote Crafting | Choose a recipe and fetch missing ingredients from the backpack and linked network, preserving occupied slots. |

## Remote Battery

Craft it from Sophisticated's Battery Upgrade. It can share a backpack with a Battery Upgrade and takes no inventory columns; a backpack holds one Remote Battery.

1. Install it in the backpack and [link it](linking.md) to your network.
2. Use the three toggles to choose what is charged: **hands and armor** (on by default), **player inventory** (on by default) and **items in this backpack** (off by default).
3. Choose **Linked network first** (default) or **Backpack first**. The backpack source is a Battery Upgrade installed in the same backpack; whatever the first source cannot cover comes from the other.

It charges items that accept Forge Energy (FE), at the same rate as the backpack's Battery Upgrade, while a player carries the backpack. Only single items are charged, never stacks or other backpacks. A placed backpack does not charge anything.

The network's own power always keeps 20% of its capacity, so charging never leaves the network without power; server administrators can change this share with `remoteBattery.networkReserveRatio` in the server configuration. Stored energy has no reserve and can be used up completely. Energy stored in the network comes first, before the network's own power:

- **AE2:** with Applied Flux installed, FE in FE storage cells and in energy blocks reached through storage buses is used first. After that, the network's own power is used, converted at 1 AE = 2 FE.
- **Refined Storage (1.21.1 and 26.1.2):** with Refined Types installed, FE in energy disks, energy storage blocks and energy blocks reached through external storage is used first. After that, the controller's energy is used.
- **Integrated Dynamics:** batteries and Integrated Tunnels energy interfaces on the network are all stored energy. FE and RF are the same unit, so no conversion is needed.

Tom's Simple Storage has no energy, so a Remote Battery linked to it pauses and shows a message in its tab.

## Remote Auto-Smelting

Craft it from Sophisticated's Auto-Smelting Upgrade; furnace slots and filters are kept. It cannot share a backpack with a Smelting or Auto-Smelting Upgrade.

- **Input:** items come only from the backpack. As with the native upgrade, add them to the input filter or switch that filter to a block list.
- **Output:** **Linked network first** (default) or **Backpack first**. Whatever does not fit goes to the other destination, or waits in the output slot.
- **Fuel:** the fuel filter chooses what is taken from the network and the **Fuel** button chooses how many at a time (1, 8, 16, 32 or 64; 8 by default). With an empty filter, any fuel works, coal first, but tools and items carrying custom data are never taken. With Backpack first, the network is used only when the backpack has no suitable fuel.
- **Empty containers**, such as the bucket left by a lava bucket, return to the network, then the backpack, or stay in the fuel slot.
- A placed backpack uses the nearest player within 3 blocks for network access. Without one, it keeps smelting with what the backpack holds.

See [Linking upgrades](linking.md) and [Filters and source priority](filters.md) for setup and configuration details.

Restock can retrieve several stacks of the same item in one click, up to available stock and backpack capacity. Very large requests may reach an operation limit; click again to continue.
