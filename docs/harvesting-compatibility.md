# Right-click harvesting compatibility

[English guide](en.md) · [Руководство](ru.md) · [Validation](testing.md)

Satisfying Harvest only observes client input and server-confirmed block states.
It never harvests crops, computes loot or sends custom gameplay packets. No
harvesting mod is required to load it.

## Detection

A supported mature plant changing to an earlier age of the same crop is sufficient
confirmation, including updates caused by another player or an area-harvesting
mod. Torchflower-to-young-torchflower transitions are also recognised. Ordinary
growth, bone meal, failed use and use of immature plants do not match this rule.

For removal followed by replanting in separate packets, a local right click on a
mature plant opens a twelve-tick context. Confirmed removals within eight blocks
and one vertical block wait up to eight client ticks for a matching young crop.
The original mature texture survives the air transition. A successful replant
produces one cut; an expired removal produces the destruction response instead.
Starting a left-click attack clears input contexts, so subsequent ordinary
breaking and manual planting remain separate actions. Repeated confirmations are
suppressed for eight ticks. All queues are bounded and cleared on world changes.

The seven-tick cut envelope retains the mature visual model for its first two
ticks, bends it and then gives the young plant a short spring recovery. Fragments
start at the cut boundary. These are renderer-only choices: the server's young
block state and collision shape are never replaced. Dense update batches stagger
starts by zero to two ticks and lower per-crop particle density.

## Investigated implementations

The relevant source branches were inspected on 29 October 2026:

| Mod | Source path | State change relevant to supported crops |
| --- | --- | --- |
| Harvest with Ease | [HarvestHandler, 1.21](https://github.com/Crystal-Nest/harvest-with-ease/blob/1.21/common/src/main/java/it/crystalnest/harvest_with_ease/handler/HarvestHandler.java) | Sets the base crop age to zero; tall upper blocks can be removed |
| RightClickHarvest | [RightClickHarvest, 1.21.1](https://github.com/JamCoreModding/right-click-harvest/blob/1.21.1/common/src/main/java/io/github/jamalam360/rightclickharvest/RightClickHarvest.java) | Server-side replant callback resets the crop age; radius harvest sends neighbour updates |
| Actually Harvest | [HarvestEventHandler, 1.21.1](https://github.com/wendall911/ActuallyHarvest/blob/1.21.1/Common/src/main/java/actuallyharvest/event/HarvestEventHandler.java) | Updates to the configured replant state; disabled replanting destroys the crop |

This common state-transition contract avoids coupling the mod to optional APIs
or harvesting-mod classes. See the validation record for actual runtime tests;
source inspection alone does not establish runtime compatibility.

## Limits

- Only plants explicitly known to `CropTraits` or registered through its adapter
  API are recognised. Arbitrary custom age properties and models are not guessed.
- A server command or automation that resets a mature supported crop is visually
  indistinguishable from harvesting and receives the same cut response.
- An air/replant sequence spanning more than eight client ticks, or caused by a
  remote player without a local input context, appears as destruction and planting.
  Direct mature-to-young resets do not need a local input context or nearby radius.
- Static plants, two-block pitcher geometry and crops exceeding the existing
  dynamic-renderer capacity receive particles but cannot show a full cut envelope.
  Busy chunk rebuilding can consume part of the short animation before upload.
- Harvesting mods may emit their own particles. Satisfying Harvest's limits cover
  its own particles; they cannot cap another mod's particles or vanilla effects.
- Source paths identify moving version branches, not a guarantee about all future
  releases or every harvesting configuration.

Сбор по ПКМ должен предоставлять другой мод. Здесь добавлено только визуальное
сопровождение подтверждённого сброса возраста. Неизвестные культуры требуют
адаптера. Для раздельных пакетов удаления/пересадки окно ожидания — 8 клиентских
тиков после удаления; слишком поздняя пересадка выглядит как разрушение и посадка.
Сброс возраста серверной командой неотличим от успешного сбора. Проверенные
загрузчики и моды перечислены в протоколе, а не подразумеваются этой таблицей.
