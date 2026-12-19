# VaperWorks

[Русский](README.md) · [Releases and release notes](https://github.com/FlashTurbo2021/VaperWorks/releases)

A client-side mod for Minecraft Java Edition on Fabric. It adds phones with MAX, calls, a camera and a gallery, as well as laptops, boomboxes and 3D item models.

## Installation

1. Download the Minecraft 26.3 JAR from [GitHub Releases](https://github.com/FlashTurbo2021/VaperWorks/releases). For 1.21.11, build the mod from source using the command below.
2. Install Fabric Loader and Fabric API for the same Minecraft version. Place the mod JAR in the client's `mods` folder.
3. Install Simple Voice Chat for voice calls. Multiplayer voice calls require a server that supports Simple Voice Chat.

| Minecraft | Java runtime | Build from source |
| --- | --- | --- |
| Fabric 26.3 | 25 | `gradle -PminecraftTarget=26.3 build` |
| Fabric 1.21.11 | 21 | `gradle build` |

Run Gradle with JDK 25. The JARs are written to `build/client-26.3/libs` and `build/client-1.21.11/libs`, respectively.

In 26.3, F6 raises the phone, arrow keys and Enter operate its apps, F7 switches between the held phone and the full interface, and F8 folds or unfolds compatible models. You can rebind these keys in Minecraft's controls settings.

[Compatibility and verification](docs/MIGRATION_STATUS.md) · [MAX relay setup](relay/README.md)

## CurseForge distribution

`gradle -PminecraftTarget=26.3 -PcurseforgeRelease build` writes the JAR to
`build/curseforge-26.3/libs`. Embedded Chromium and DOOM are omitted and
their apps are hidden. Updates are installed manually from CurseForge.

MAX is off by default. Phone Settings → MAX service lets players consent
or disconnect. The service receives the nickname, UUID, server address
and data for the features used: messages, photos, voice messages and the
Minecraft world scene during video calls. Endpoints are built into the code:
`https://nefthelp.ru/api`, fallback `https://max.169.40.37.218.sslip.io/api`.
Voice calls use separately installed Simple Voice Chat; the video camera
shows Minecraft, not a physical webcam. Voice-message recording requires
pressing the recording button and displays a recording indicator.
