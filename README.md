[English](README.md) | [简体中文](README.zh-CN.md)

# Xuanhuan Earth (`earth_xuanxue`)

Standalone large-scale **Eastern cultivation (Xuanhuan)** mod for Minecraft (`Xuanhuan Earth / 玄幻地球`, namespace `earth_xuanxue`, migrating legacy `earth_online_xuanhuan` IDs and `earth_online_arcana.*` data automatically). Fully playable standalone with optional integrations for `earth_core`, `earth_human`, and `earth_magic`.

- **Target**: Minecraft `26.1.2` / NeoForge `26.1.2.124` / JDK `25`
- **Current Version**: `0.7.0-alpha.15` (`earth-xuanxue-neoforge-26.1.2-0.7.0-alpha.15.jar`)

## Core Features

- **World Qi Field & Gathering Loop**: Chunk-level Qi fields, spirit veins, spirit springs, spirit soil, Qi-seeking compass, alchemy furnaces, talisman desks, and multi-block spirit-gathering arrays.
- **Portable Cultivation & Six Major Realms**: Configurable cultivation panel (`K`, 72% portable efficiency; meditation cushion gives full efficiency and bonus gathering), active arts (`V`), 4 independent 1–10 level routes, 6 major cultivation realms (Mortal to Deity Transformation), and real operational rewards (fasting reduces hunger loss, body tempering reduces damage, embryonic breathing reduces underwater air loss).
- **Alchemy, Talismans & Spirit Artifacts**: 6 progressive elixirs, pre-charged talismans (24 AEU sealed at the talisman desk, 1 mana to cast), rechargeable spirit stones (120 AEU), and 4 rechargeable spirit artifacts.
- **5 Spirit Beasts, 3 Cultivator Residents & 5 Settlement Types**: Multi-jointed articulated models with emissive night eyes, 1–5 tier beast growth, 14 custom particle types, 5 climate palettes, and 4 procedural layouts (`CROSS`, `STREET`, `HALL`, `RING`).
- **Design Docs**: [Shared Mana & Cultivation](docs/shared-mana-and-cultivation.md) · [Arcana Field Plan](docs/arcana-field-and-meditation-plan.md) · [Ecosystem Contract](docs/ecosystem-integration-contract.md) · [Large-Scale Plan](docs/large-scale-development-plan.md).

## Build

```powershell
cd neoforge-26.1.2
.\gradlew.bat build --no-daemon --offline
```

## Governance & Compliance

- [NOTICE.md](./NOTICE.md) — Original authorship, public API/format references & non-affiliation notice
- [CONTRIBUTING.md](./CONTRIBUTING.md) — Contribution & bilingual documentation guidelines
- [SECURITY.md](./SECURITY.md) — Security policy & issue reporting
- [CHANGELOG.md](./CHANGELOG.md) — Version history
- [LICENSE](./LICENSE) — GNU AGPLv3
