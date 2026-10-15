# Versioning

Reinhardt's HBM NeoforgePort releases use the format `RyyMMddnn`.

- `R` identifies an official release.
- `yy` is the two-digit release year.
- `MM` is the two-digit release month.
- `dd` is the two-digit release day.
- `nn` is the two-digit iteration for that day, beginning at `01` and increasing for each additional release on the same day.

For example, the first official release on 2026-10-06 is `R26100601`; a second release on that date would be `R26100602`.

NeoForge requires the version inside `neoforge.mods.toml` to begin with a digit. Therefore the packaged mod metadata uses `1.0.0-RyyMMddnn`, while the distribution filename and public release identifier remain exactly `RyyMMddnn`. This is one release, not two version schemes.
