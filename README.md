# Vaporworks 2.1.33 — Fabric 1.21.11 и 26.3

Поддерживаются две отдельные сборки с одинаковым набором функций и общими ресурсами интерфейса, моделей и текстур.

| Minecraft | Сборка | JAR |
|---|---|---|
| 1.21.11 / Java 21 | `gradle build` | `build/client-1.21.11/libs/vaporworks-2.1.33-client+mc1.21.11.jar` |
| 26.3 / Java 25 | `gradle -PminecraftTarget=26.3 build` | `build/client-26.3/libs/vaporworks-2.1.33-client+mc26.3.jar` |

Для Gradle используйте JDK 25 и Gradle 9.6.1; игровая Java выбирается отдельно для каждой цели. Устанавливайте один JAR под свою версию Minecraft вместе с соответствующим Fabric API. [Состояние порта и проверки](docs/MIGRATION_STATUS.md).

# Клиентская версия 2.1.17 / Minecraft Fabric 1.21.11

Восстановлены исходный телефон и его локальные приложения; MAX подключён к внешнему relay. [Функции телефона и ограничения](docs/client-1.21.11/PHONE.md). Активная сборка использует Java 21 и Minecraft 1.21.11. [Установка и совместимость](docs/client-1.21.11/README.md). Исходники 26.3 сохранены отдельно.

# Клиентская версия 2.0 / Minecraft Fabric 26.3

Текущая сборка использует только клиентские исходники. [Установка, управление и ограничения](docs/client-only/README.md). [Внешний сервис MAX и дыма](relay/README.md). Старые описания ниже относятся к серверно-клиентской версии.

# Обновление 1.26.0

Переносной бумбокс из «Долбериса»: пластинки, зарядка и ношение на плече. [Управление и установка](CHANGELOG-1.26.0.txt).

# Обновление 1.25.14

Исправлены кодеки Twitch и чёткость браузера телефона. Используется отдельный профиль Chrome; при отсутствии Chrome официальный браузер автоматически загружается при первом запуске приложения. [Изменения](CHANGELOG-1.25.14.txt).

# Обновление 1.15.3

Исправлено поглощение запросов покупки фоновым обновлением телефона. Убраны тени текста кнопок, повышена детализация шрифта и сглажены края. [Установка](CHANGELOG-1.15.3.txt).

# Обновление 1.15.2

Исправлена оплата модсами через ранние версии KPKH Buyer: поддержаны старый и новый API списания. [Изменения](CHANGELOG-1.15.2.txt).

# Обновление 1.15.1

Запись дисков через отдельное приложение телефона за 100 модсов KPKH Buyer. Требуется обновлённый CustomDiscs на сервере. [Установка и настройки](docs/PHONE-DISCS.md).

# Обновление 1.15.0

Телефон в стиле One UI, настройки, фото Camerapture, голосовые и звонки Simple Voice Chat. Подробности: [PHONE-COMMUNICATIONS](docs/PHONE-COMMUNICATIONS.md).

# Vaporworks for Fabric 26.3

Version 1.14.1 switches RGB paint to casino coins (100), retains KPKH payment for elytra and disables phone equip dips and right-click swings. The current release JAR is `build/libs/vaporworks-1.15.3+mc26.3.jar`.

Version 1.14.0 increases smoke density, replaces phone button sprites with custom controls, restricts the store to KPKH-paid elytra subscriptions and adds paid RGB shell customization. See [details](docs/PHONE-CUSTOMIZATION.md) and [changelog](CHANGELOG-1.14.0.txt).

Version 1.13.0 adds five Create sequenced assemblies for the phone and its four components (54 operations), plus a rechargeable 120,000 FE battery and server-driven screen power consumption. See [manufacturing and charging](docs/PHONE-MANUFACTURING.md) and [changelog](CHANGELOG-1.13.0.txt).

Version 1.12.1 adds a 24-hour elytra subscription in the phone store, paid from KPKH Buyer. Requires the companion Elytra Control 1.0.2 on the server. See [installation and subscription details](docs/ELYTRA-SUBSCRIPTION.md) and [changelog](CHANGELOG-1.12.1.txt).

Version 1.12.0 makes the Samsung phone usable with a large held model and right-click apps: a Vaporworks store, a virtual-coin slot machine and the in-game Макс private messenger. Accounts and offline messages persist in the world. See [phone details](docs/PHONE.md) and [changelog](CHANGELOG-1.12.0.txt).

Version 1.11.0 adds gradual exhalations, expanding and fading smoke, and local wakes from moving players and mobs. See [the smoke implementation notes](docs/SMOKE.md) and [changelog](CHANGELOG-1.11.0.txt).

Version 1.10.0 added three placeable hookahs with shared bowls, eight tobacco flavors, persistent water/coal/heat, purge controls and visible hoses, plus 30 Lost Vape Centaurus M200 variants (5–200 W, 6 ml, 64,000 FE). It also fixed empty snus/cigarette crafting results in Minecraft 26.3. See [the usage guide](docs/HOOKAHS-AND-CENTAURUS.md).

3D voxel devices for Fabric 26.3: five original disposables (Aura, Nova, Breeze, Pulse, Neon), 40 PAFOS Bad Girl flavor variants, five pods (Orbit, XROS 5 Mini, XROS 4, Caliburn G3, Argus G2) and three box mods (Forge, Aegis Legend, Drag S). PAFOS Lemon Cactus has a dedicated compact 3D silhouette inspired by the supplied reference: lime body, ribbed silver shoulders, raised badge, black mouthpiece and front branding; all other flavors share the silhouette with their own colored material atlases. The PAFOS textures and voxel geometry are generated assets, not imported product imagery. Install on both client and server with Fabric API, Create Fly, and Create Crafts & Additions. Box mods, pods and PAFOS devices charge on a powered Tesla coil when passed across it on a Create belt. The original five disposables start charged and cannot be recharged.

Hold right-click to draw for up to four seconds. Drawing slows movement, makes large translucent clouds near the mouth, and plays an inhaling sound. Releasing makes a larger vapor cloud and plays an exhaling sound. The vapor volume scales with wattage during both draw and exhale. Liquid varieties tint the vapor and vary its density: Fog is ultra-thick, Cloud is thick and pale blue, Berry is pink, Mint is thinner and teal, and Citrus is amber. A typical one-second draw uses only a few hundredths of a milliliter; consumption scales with draw time and wattage. Shift-right-click a reusable device to change wattage. Put a juice bottle or replacement coil in the opposite hand and right-click to service it. Empty Orbit pods accept a replacement cartridge. Each puff consumes FE and juice, heats the device and wears the coil. Excess heat or a worn-out coil causes a burnt puff and brief nausea. Existing 1.0.x item stacks migrate their whole-milliliter liquid value automatically when next used.

Creative-only items `vaporworks:infinite_coil` and `vaporworks:infinite_juice` have no recipes. The special coil can be fitted to every device (including disposables) by holding it in the other hand and right-clicking the device. It wears down but cannot cause burnt puffs; with an empty offhand, Shift+left-click while holding the device to remove it, preserving its remaining condition. Shift+right-click adjusts wattage on reusable devices. Right-click the single infinite bottle to cycle through all available flavors; hold it in the other hand to refill a reusable device without consuming the bottle. Devices still use FE and liquid. Mixing two flavors in a non-empty tank produces a bad mixture with gray vapor and nausea after a puff; refill an empty tank to avoid mixing.

To roll a cigarette, hold rolling paper in the main/right hand and a tobacco pouch in the off/left hand, then hold right-click for 1.5 seconds. One paper and one of the pouch's 20 portions produce exactly one hand-rolled cigarette. Releasing early consumes nothing. The old crafting-table recipe for hand-rolled cigarettes is removed.

Loose tobacco and rolling paper craft cigarettes and hand rolls. Cigarettes produce smoke after release; mint and berry snus tins each provide 20 portions without smoke. Completed uses build a persistent nicotine-dependence meter. With prolonged abstinence, dependent players temporarily slow down (and at high dependence become hungry); abstinence gradually clears the meter and cannot kill a player directly.

The Forge box ranges from 10 to 80 W in 5 W steps. The Orbit pod ranges from 6 to 20 W in 2 W steps. All item state is stored in item components and checked on the server. Mechanical charging uses Team Reborn Energy's item storage, the same API used by Crafts & Additions Tesla coils. The Tesla coil must have FE available and should not be powered by a redstone signal while a player is in its shock range.

The vapor cloud is emitted after releasing right-click, not while drawing. Nova and Pulse disposables have a rare 1-in-1500 completed-puff chance of bursting; Neon has a 1-in-1200 chance. A burst ignites and lightly damages only its holder, destroys the disposable, and never damages blocks.

Original voxel models are generated by `python3 generate_assets.py`; Pillow is optional but needed for the tiny PAFOS body lettering. Build with `JAVA_HOME=/usr/lib/jvm/java-25-openjdk ../gradlew build --offline` from this directory. The output is `build/libs/vaporworks-1.5.0+mc26.3.jar`.


### Бумбокс 1.27.0

Приложение **Музыка** устанавливается через маркет телефона. Управляет бумбоксом в инвентаре или ближайшим своим бумбоксом в радиусе 24 блоков: питание, пауза, громкость, извлечение пластинки. На дисплее корпуса отображаются трек, время и заряд; динамики анимированы.

**Shift + ПКМ по блоку** — поставить; **Shift + ПКМ по установленному бумбоксу** — забрать. В Долберис доступны четыре оформления; цена задаётся `boomboxSkinPrice` (по умолчанию 150 модсов KPKH Buyer). Зарядная станция не добавлена.

Для записанных пластинок нужен **CustomDiscs-SVC 2.7.0-fabric.7+26.3**: он поддерживает перемещение источника, паузу, громкость и приглушение через стены. Подробности проверки: [boombox-1.27.0](docs/verification/boombox-1.27.0.md).

### 2.1.16
Курсор, выделение и щелчки в полях телефона используют метрики телефонного шрифта. Ремень бумбокса проходит объёмной лентой через плечо к корпусу вместо вертикальных полос.

### 2.1.17
Исправлена совместимость переименованных моделей с Resource Packs Fusion (RPF 1.4.7): визуальная копия предмета готовится до выбора модели RPF.

### Ultimate DOOM

Обе клиентские сборки включают Ultimate DOOM из `/home/flash/DOOM.WAD` по умолчанию. Другой путь можно задать через `-PpersonalDoomWad=/path/to/DOOM.WAD`. Файл обязателен для сборки. Freedoom больше не включается и не используется как запасной вариант. При запуске встроенный WAD заменяет старую копию в `vaporworks/doom/DOOM.WAD`.
