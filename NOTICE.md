# Notices

[Applied Energistics 2](https://github.com/AppliedEnergistics/Applied-Energistics-2) is by AlgorithmX2, Team Applied Energistics and contributors. This fork is based on version 26.1.16-beta.

GTOCEuM has modified it since December 11, 2026. The changes cover pattern providers, batch dispatch, interfaces, export buses, item and fluid P2P tunnels, storage mounts, terminals, machine-hosted crafting CPUs, brushable Sky Stone, the Spatial Anchor's overlay and the new ME Facility Management Terminal. They are under the licenses below. The source of a JAR is the commit it was built from in the [fork](https://github.com/ajtn123/Applied-Energistics-2).

The GTOCEuM fork uses GregTech's silicon ingot in its item definition, tags, Fluix Researcher trade
and guide. It omits the separate AE2 silicon item and its smelting and blasting recipes.

## Licenses

A file with a license in its header follows that. The others follow this table. In JARs, all texts are in `LICENSES/`.

| Files | License |
| --- | --- |
| Code | LGPL-3.0 or later (`LICENSE`), which adds permissions to [GPL-3.0](LICENSES/GPL-3.0.txt) |
| Public API in `appeng/api/` | MIT (`src/main/java/appeng/api/LICENSE`) |
| Textures and models, copyright (c) 2020 Ridanisaurus Rid and (c) 2013–2020 AlgorithmX2 et al. | [CC BY-NC-SA 3.0](LICENSES/CC-BY-NC-SA-3.0.txt) |
| Texts and translations | [CC0 1.0](LICENSES/CC0-1.0.txt) |
| [Click sound of the guidebook](https://freesound.org/people/EminYILDIRIM/sounds/536108/) by EminYILDIRIM | [CC BY 4.0](LICENSES/CC-BY-4.0.txt) |
| `appeng/thirdparty/codechicken/` from [CodeChickenLib](https://github.com/TheCBProject/CodeChickenLib) by covers1624 | LGPL-2.1 or later |
| `appeng/server/testworld/RectanglePacking` from [potpack](https://github.com/mapbox/potpack) by Mapbox | [ISC](LICENSES/ISC-potpack.txt) |

Upstream's `NOTICE` (in the JAR's root, in the source under `src/main/resources/`) credits the libraries.

## GregTech Odyssey

Some of the changes come from the [GTO Edition](https://github.com/GregTech-Odyssey/Applied-Energistics-2-gto) by GregTech Odyssey, which has the same licenses:

- Gameplay from the commits `4819b8a1`, `f8b86dc1`, `8634efed`, `eecfc65f`, `414cebe4` and `b3ade9bf`.
- The textures of the ME Facility Management Terminal at `44532b35`. Its models adapt AE2's Pattern Access Terminal.

Pattern providers and machine-hosted crafting CPUs follow the behavior of [GTOCore](https://github.com/GregTech-Odyssey/GTOCore-Main/tree/26873b5716bd16a2bec1817a1fefa75512d221d2) and contain none of its code.
