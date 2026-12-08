# Changelog

All notable changes to `xxsx-mc-earth-xuanxue` are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [0.11.1] - 2026-12-08

### §7.3/§7.5 BadMat & Lang Cleanup Patch (Strict Patch Bump Only)
- **0 BadMat Recipes**: Replaced `minecraft:redstone` with `minecraft:red_dye` in `cinnabar_spirit_ink.json` & `cinnabar_spirit_ink_from_earth_materials.json`, `minecraft:glowstone_dust` with `minecraft:lantern` + `earth_xuanxue:spirit_crystal_shard` in `lantern_rod.json`, and `minecraft:redstone` with `minecraft:ink_sac` in `qi_guiding_manual.json`.
- **0 `[LANG-DUP-NAME]`**: Cleaned all 11 duplicate `item.earth_xuanxue.*` lang entries across `en_us`/`zh_cn`.
- **Automated §7.3/§7.5 Compliance Gate**: Added `XuanhuanStage10ComplianceTest` verifying 0 BadMat, 0 `[LANG-DUP-NAME]`, 0 `NoopRenderer`, and JEI integrity alongside `:verifyArcanaBalance`.

## [Unreleased]

### Added
- Standardized bilingual documentation (`README.md` + `README.zh-CN.md`) and repository governance files (`NOTICE.md`, `CONTRIBUTING.md`, `SECURITY.md`, `CHANGELOG.md`).
- Baseline summary: 地球（硬核）系列 · 地球：玄学 (earth_xuanxue) — Qi Field, 3D Diffusing Spirit Spring, Dissolution/Forging, Lootr-Compatible Settlements, Alchemy, Talismans & Astral Sovereign (NeoForge 26.1.2 / AGPL-3.0).
