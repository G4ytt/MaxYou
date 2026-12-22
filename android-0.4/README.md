# MaxYou 0.4.0 для Android

В этом каталоге находятся изменения MaxYou, сценарии сборки и тесты. За основу взята версия WhiteMAX 26.34.1-1.5.3. Происхождение компонентов и условия использования описаны в [NOTICE.md](NOTICE.md).

## Сборка без подписи

Скачайте весь репозиторий. Для монохромной иконки и уведомлений нужны файлы `maxyou_mark.xml` и `ic_stat_maxyou.xml` из [ресурсов клиента](../client/composeApp/src/androidMain/res/drawable).

Для сборки в Windows установите PowerShell 7, Git for Windows, JDK 17, Python 3.12, Android SDK Platform 36 и Build Tools 36.0.0. Проверьте, что в `PATH` доступны `git.exe`, `curl.exe`, `java.exe`, `javac.exe`, `jar.exe` и `python`. Укажите путь к Android SDK в `ANDROID_HOME` или передайте его через параметр `-Sdk`.

Запускайте сборку из корня репозитория.

```powershell
pwsh -NoProfile -File .\android-0.4\build-release.ps1
```

При первом запуске нужен доступ к GitHub. Сценарий загружает исходное дерево WhiteMAX и Apktool 2.12.0 в `build/whitebase`, проверяет идентификатор дерева и SHA-256 инструмента. Затем он применяет изменения к рабочей копии, компилирует Java-классы и проверяет манифест, состав APK, выравнивание и версию пакета.

В каталоге `build/whitelab/release/out` появятся `MaxYou-0.4.0-unsigned.apk` и контрольная сумма `SHA256SUMS`. Параметр `-Destination` меняет выходной каталог. После успешной полной сборки можно использовать `-OnlyOptions`, если менялись только Java-классы.

## Подпись для установки

Android требует подписи APK. Для собственной сборки задайте в окружении процесса `MAXYOU_KEYSTORE` (путь к хранилищу), `MAXYOU_KEY_ALIAS` (имя ключа), `MAXYOU_STORE_PASSWORD` и `MAXYOU_KEY_PASSWORD`. Храните ключ и пароли вне репозитория.

```powershell
pwsh -NoProfile -File .\android-0.4\build-release.ps1 -Sign
```

Сценарий проверит подпись и сохранит `MaxYou-0.4.0.apk`. Сборка с другим ключом не обновит уже установленное приложение с тем же именем пакета `dev.g4ytt.maxyou`.

## Тесты на эмуляторе

Установите Android SDK Platform-Tools. Запустите отдельный эмулятор `MaxYouWhiteTest`, включите на нём авиарежим и задайте переменные подписи. Первый тест проверяет архив на вымышленных сообщениях в отдельном приложении. Второй проверяет ленту и вход в настройки внутри MaxYou, поэтому для него установите версию 0.4.0, подписанную тем же ключом, что и тест.

```powershell
pwsh -NoProfile -File .\android-0.4\tests\run.ps1
pwsh -NoProfile -File .\android-0.4\tests\integration.ps1
```

По умолчанию оба сценария используют устройство `emulator-5554` и порт ADB `5037`. Параметры `-AvdName`, `-Serial` и `-AdbPort` позволяют указать другие значения. Тестовые компоненты в APK MaxYou не входят.
