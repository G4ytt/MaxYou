# Сборка MaxYou

Для **0.4.0** используйте [инструкцию Android](../android-0.4/README.md).

## Версия 0.3.0

Открывайте папку `client` в Android Studio. Внутри находится проект Kotlin Multiplatform с одним модулем `composeApp`. В репозитории есть Gradle Wrapper 8.9.

## Что установить

- JDK 17
- Android SDK Platform 36
- Android SDK Build Tools 34.0.0 и 35.0.0
- Android SDK Platform Tools для установки и тестов на эмуляторе

Задайте `JAVA_HOME` и `ANDROID_HOME`. Для первой сборки нужен интернет.

## Windows

Из корня репозитория запустите PowerShell.

```powershell
.\build.ps1
```

Скрипт находит JDK 17, запускает Gradle Wrapper, проверяет подпись и копирует APK в `build/MaxYou.apk`. Кэш Gradle и временные файлы сборки остаются в `build`. Если у вас несколько SDK или JDK, передайте пути явно.

```powershell
.\build.ps1 -Sdk $env:ANDROID_HOME -Jdk $env:JAVA_HOME
```

Чтобы запустить тесты и собрать установочные файлы приложения и тестов, выполните одну команду.

```powershell
.\build.ps1 -Tasks ':composeApp:desktopTest', ':composeApp:assembleDebug', ':composeApp:assembleDebugAndroidTest'
```

## Linux и macOS

```sh
cd client
./gradlew :composeApp:desktopTest :composeApp:assembleDebug :composeApp:assembleDebugAndroidTest
```

APK находится в `client/composeApp/build/outputs/apk/debug/composeApp-debug.apk` относительно корня репозитория. В Windows для работы из папки `client` используйте `.\gradlew.bat`.

## Проверка на Android

Сборка тестового APK сама по себе не запускает тесты. Подключите отдельный эмулятор без личных аккаунтов и выполните из папки `client` команду для своей оболочки.

```sh
./gradlew :composeApp:connectedDebugAndroidTest
```

Тесты проверяют независимость сеансов, тем и черновиков, а также положение переписки при получении новых сообщений. Для ручной проверки есть [деморежим](../README.md#с-чего-начать).

## Подпись

Для локальной сборки Android Gradle Plugin создаёт тестовый ключ. При наличии `build/maxyou-debug.jks` проект использует этот ключ для совместимости с предыдущими локальными сборками. Самостоятельно подписанный APK с другим ключом не установится поверх прежней версии с тем же идентификатором.

Для сборки релизного варианта задайте в окружении `MAXYOU_KEYSTORE` (абсолютный путь), `MAXYOU_KEYSTORE_PASSWORD`, `MAXYOU_KEY_ALIAS` и `MAXYOU_KEY_PASSWORD`. Запустите из папки `client` команду `./gradlew :composeApp:assembleRelease`. Выходной каталог — `composeApp/build/outputs/apk/release/`. Без хранилища ключей результат останется неподписанным.

Перед распространением проверьте подпись APK через `apksigner verify --print-certs` и сравните сертификат с предыдущей версией. Не добавляйте ключи и пароли в Git. Автоматическая проверка проекта не использует релизные ключи и ничего не публикует.
