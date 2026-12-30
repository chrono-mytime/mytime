# Changelog — 我的时间 (My Time)

## v1.5.1 — Generator multiplier fix, solar neighbor fix and BE update sync

- Fuel generator `serverTick` now generates from `getGenerationRateExact()`: `generatorOutputMultiplier` and `balance.maxGeneratedFePerTick` affect real FE output (not just the GUI number); fuel is consumed proportionally to the FE actually produced.
- Fixed `SolarPanelBlockEntity.pushEnergy` neighbor exclusion (was `SolarPanelBlockEntity` twice, missing `WindTurbineBlockEntity`); solar panels no longer feed adjacent wind turbines/generators.
- All four block entities now override `getUpdateTag(HolderLookup.Provider)` and `getUpdatePacket()` (`ClientboundBlockEntityDataPacket.create(this)`), so `sendBlockUpdated` from side-config buttons and tier upgrades actually syncs persistent fields to clients.
- Unified speed-cap comment/constant: exponent capped by `min(Config.SPEED_EXPONENT_CAP, MAX_SPEED_EXPONENT)` (default/hard cap 60).
- Tests: 2 new GameTests (`generatorOutputMultiplierAndCapAffectOutput`, `blockEntityUpdatePacketsAreProvided`); 37 total (v1.5.0 had 35, +2).

## v1.5.0 — Wrench detection, overflow safety and NBT sanitization

- Wrench detection: removed the `configurator` substring match (Mekanism Configurator is no longer treated as a wrench). Now uses `c:tools/wrench`, `c:tools/wrenches`, `forge:tools/wrench`, an explicit whitelist (Create, AE2, Thermal, Powah) and ids `wrench` / `*_wrench` / `wrench_*`.
- Added `wrench.requireSneak` (default false); wrench priority documented (wrench > tier core > fluid container > open GUI) and handled in `Block#useItemOn` before item `useOn`.
- Numeric safety: `SafeMath` saturating floor/add, generation capped by `balance.maxGeneratedFePerTick` (default Long.MAX_VALUE), storage transfer limit capped at 2^60, Wind/Solar fractional accumulation clamped; no long wrap at 2^60 speed.
- NBT sanitization on load for saves, wrench items and forged `BLOCK_ENTITY_DATA`: invalid items cleared, stack sizes clamped (upgrades 32, charge slots 1, normal 64), invalid liquid cleared, energy clamped to capacity (storage clamp now happens after the upgrade cache refresh), burn ticks bounded. Only persistent fields are saved (caches never written).
- Storage GUI shows own energy / own capacity alongside network totals; tooltip explains fill/drain order and representative takeover when its chunk unloads.
- Config additions: `performance.networkTickInterval` (default 1), `balance.maxGeneratedFePerTick` (default Long.MAX_VALUE), `wrench.requireSneak` (default false).
- Tests: 2 new GameTests (`hugeSpeedDoesNotOverflow`, `forgedBlockEntityDataIsSanitized`) plus whitelist/requireSneak assertions; 35 total (v1.4.0 had 33, +2).

## v1.4.0 — Wrench dismantling

- Added the **My Time Wrench** (`mytime:wrench`, recipe 4 iron ingots + 1 gold ingot) and wrench dismantling for all four machine types (generators, wind turbines, solar panels, energy storages).
  - Right-click with a wrench picks the machine up as an item that keeps energy, solid/liquid fuel, residue, upgrades, charge-slot items, side configuration and auto I/O flag via vanilla `BLOCK_ENTITY_DATA`; placing it down restores everything.
  - Also recognizes common modded wrenches: tags `c:tools/wrench`, `c:tools/wrenches`, `forge:tools/wrench`, and item ids containing `wrench` or `configurator` (Create, AE2, Thermal, Powah, Mekanism, ...).
  - No extra drops / no storage energy redistribution during wrench pickup (energy travels inside the item; totals stay conserved).
- Added 2 GameTests (`wrenchDismantlePreservesContents`, `wrenchDismantleStorageKeepsEnergy`), 33 tests total.

## v1.3.1 — Wind turbine occlusion fix

- Wind turbine block now has `noOcclusion()` and a matching non-full VoxelShape (base + pole + nacelle, up to 14/16 block height).
  - Fixes adjacent block faces being culled around the small turbine model (they previously became invisible / showed sky through holes).
  - Empty corners of the turbine block can now be seen/targeted through so blocks behind can be interacted with.
  - Generators, solar panels and energy storages stay full-cube occluding blocks as before.
- Added GameTest `windTurbineDoesNotOccludeNeighbors` (31 tests total).

## v1.3.0 — Performance, compatibility and safety pass

### Performance
- **Open-sky check is now cached and cheap**: O(1) heightmap fast path in the common case, block-column walk only when something is above, cached per machine with immediate invalidation on neighbor changes and a configurable periodic refresh (`skyCheckIntervalTicks`, default 40).
- **Upgrade stats are cached** in all four machines (generator / wind turbine / solar panel / energy storage): counts, total, speed multiplier, capacity and efficiency multipliers are recomputed only when the inventory changes instead of scanning 32 slots every tick.
- **Energy storage networks use a cached `NetworkState`** (representative = lowest position, member list, summed capacity, summed energy) rebuilt only when the version changes (place/remove/load/unload/tier upgrade/upgrade change). Only the representative runs the pooled charging/pushing tick, so a 256-block network costs one pass per tick instead of 256.
- **Auto I/O is clamped** by config: `autoIoMaxItemsPerCycle` (default 64) and `autoIoMaxFluidPerCycle` (default 8000). Failed target insertion keeps items in the machine (tested with a full chest).
- Extreme speed no longer loops over fuel items: at most the current fuel unit is consumed per tick, remaining burn ticks are clamped to available storage room.

### Compatibility / correctness
- **Internal 64-bit energy capability (`mytime:long_energy`)** used between My Time machines so >2.1B FE capacities/transfers work (e.g. a T5 storage filled with 2.16B FE via the long capability). External FE (`IEnergyStorage`) stays int-based: reads/calls are clamped to `Integer.MAX_VALUE`, documented in the README and in the item tooltip.
- **Storage network in unloaded chunks**: only loaded connected blocks are pooled; unloading a chunk temporarily disconnects it and loading it again rejoins automatically (each block keeps its own energy, totals are rebuilt by summing members, so no duplication or loss).
- **Exceeding the network limit**: blocks beyond `storageNetworkMaxUnits` (default 256) stay completely independent instead of partially merging.
- **Storage removal** redistributes only the removed block's own stored energy to remaining members with free room; excess is clamped to remaining capacity (no double transfer).
- **Default side configs**: generators, wind turbines and solar panels default their energy faces to **OUT**; energy storage stays **BOTH**; generator item/fluid faces stay **BOTH**. Pure generators no longer accept external FE unless the player switches a face to IN/BOTH.
- **Side-config packet validation**: each machine rejects channels it does not expose (wind/solar reject item & fluid, storage rejects fluid) and rejects out-of-range button ids; tested.
- **GUI speed tooltip** shows a localized “(capped)” marker once the configured exponent cap (default 60) is reached.
- **Storage GUI feedback**: trying to place a non-storage upgrade into storage upgrade slots shows an action-bar message.
- **Number formatting** extended to P/E suffixes.

### Configuration (`config/mytime-common.toml`)
- `generatorOutputMultiplier`, `windMultiplier`, `solarMultiplier` (default 1.0)
- `liquidFuelTicksPerMb` (default 20.0)
- `upgradeSpeedExponentCap` (default 60, range 0–60)
- `autoIoMaxItemsPerCycle` (default 64), `autoIoMaxFluidPerCycle` (default 8000)
- `skyCheckIntervalTicks` (default 40)
- `storageNetworkMaxUnits` (default 256)

### Tests
- GameTest suite expanded from 23 to **30** tests: sky transparency whitelist (air/glass/water/leaves/barrier/stone) incl. periodic refresh, long capability above int max vs standard FE clamping, auto I/O clamp + full chest no item loss, speed exponent cap boundary (60 vs 61), invalid menu button ids and unsupported channel rejection, network max-units behavior (config overridden to 3 in an isolated batch), split clamps to remaining capacity, default OUT faces.
- Client smoke test re-run for config loading, GUI and rendering.

### Not included
- JEI / Jade / WTHIT integrations, particles/sound effects, datagen migration (still generated by the Python scripts), and a layout redesign of the 32-slot GUI (the GUI is already a custom 300px-wide panel verified at 854×480 GUI scale 2).

## v1.2.0
- Removed the machine-wide 32-upgrade cap (32 slots × 32 per slot = 1024 max).
- Wind turbine redesigned with a Mekanism-style four-blade spinning rotor.
- Added five solar panel tiers with time-of-day/weather/open-sky scaling, upgrades and tier progression.

## v1.1.0
- Added wind turbines, crafting tier upgrades, stackable upgrades with per-upgrade ×2 speed, Mekanism-style six-face side configuration, five storage tiers, storage auto-linking.

## v1.0.0
- Initial release: five fuel generator tiers, upgrades, solid/liquid fuel, six-sided capabilities, energy storage block.