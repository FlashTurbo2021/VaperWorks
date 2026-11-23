# Vaporworks: two supported targets

- Preserve both Minecraft Fabric 1.21.11 and 26.3. Default build.gradle and src/client12111 are the 1.21.11 target; build.26.3.gradle and src/client263 are the 26.3 target, selected by -PminecraftTarget=26.3 in settings.gradle.
- Vaporworks 2.1.33 from src/client12111 is the port reference. Preserve its features, values, models, textures, layout and behavior; do not substitute the older src/clientOnly implementation.
- Shared assets stay shared. Adapt only platform APIs when porting; document any required visible or behavioral deviation.
- Read docs/MIGRATION_STATUS.md for validation and known limitations. Never claim a build, test, visual check or compatibility scenario passed unless it actually ran.
