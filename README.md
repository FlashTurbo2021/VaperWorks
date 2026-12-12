# VaperWorks

[English](README.en.md) · [Релизы и список изменений](https://github.com/FlashTurbo2021/VaperWorks/releases)

Клиентский мод для Minecraft Java Edition на Fabric. Добавляет телефоны с MAX, звонками, камерой и галереей, а также ноутбуки, бумбоксы и 3D-модели предметов.

## Установка

1. Скачайте JAR для Minecraft 26.3 из [GitHub Releases](https://github.com/FlashTurbo2021/VaperWorks/releases). Для 1.21.11 соберите мод из исходников по команде ниже.
2. Установите Fabric Loader и Fabric API под ту же версию Minecraft. Положите JAR мода в папку `mods` клиента.
3. Для голосовых звонков установите Simple Voice Chat. Для мультиплеера потребуется сервер с поддержкой Simple Voice Chat.

| Minecraft | Java для игры | Сборка из исходников |
| --- | --- | --- |
| Fabric 26.3 | 25 | `gradle -PminecraftTarget=26.3 build` |
| Fabric 1.21.11 | 21 | `gradle build` |

Для запуска Gradle используйте JDK 25. Готовые JAR находятся в `build/client-26.3/libs` и `build/client-1.21.11/libs` соответственно.

В 26.3 клавиша F6 поднимает телефон, стрелки и Enter управляют приложениями, F7 переключает режим в руке и большой интерфейс, а F8 складывает и раскрывает совместимые модели. Клавиши можно переназначить в настройках Minecraft.

[Совместимость и проверки](docs/MIGRATION_STATUS.md) · [Настройка реле MAX](relay/README.md)
