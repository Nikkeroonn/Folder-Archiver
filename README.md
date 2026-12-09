# Folder Archiver

**A small Windows app that watches a folder and quickly archives new files.** It runs from a portable download, with no Java installation required.

[Русская версия ниже](#folder-archiver-1)

> **Important:** After creating a ZIP, the app deletes the original file. Test with copies first and monitor a dedicated folder.

## Download and run

1. Open [Releases](../../releases/latest) and download `Folder-Archiver-windows-x64.zip`.
2. Extract the ZIP anywhere and run `Folder Archiver.exe`.
3. Choose a folder with **Browse…**, then click **Start watching** and confirm.

The app watches files placed directly in the selected folder; it does not scan subfolders. Closing the window hides the app in the Windows system tray, where watching continues. Double-click the tray icon to reopen the window. Right-click it to start or stop watching, toggle notifications, or exit.

## How it works

- Responds to filesystem events and starts processing with a short stability check (about 20 ms minimum).
- Processes up to four files at a time.
- Uses ZIP without compression for faster archiving; archives are close to the original file size.
- Deletes the source only after the ZIP has been created successfully.

Actual response time also depends on Windows, disk speed, and whether another app is still writing the file.

## Build from source

To build on Windows x64, install JDK 17 or newer and run:

```powershell
./build.ps1
```

The portable app image is created in `dist/Folder Archiver/`. This build step is for contributors; end users can download the ready-to-run ZIP from Releases.

## Publish a release

Push a version tag such as `v1.0.0`. The included GitHub Actions workflow builds the Windows portable ZIP and attaches it to a GitHub Release. See [CONTRIBUTING.md](CONTRIBUTING.md) for contributor guidance.

## License

MIT. See [LICENSE](LICENSE).

---

<a id="folder-archiver-1"></a>

# Folder Archiver (Русский)

**Небольшая программа для Windows, которая следит за папкой и быстро архивирует новые файлы.** Запускается из portable-архива, устанавливать Java не нужно.

> **Важно:** после успешного создания ZIP программа удаляет исходный файл. Сначала проверьте её на копиях и используйте отдельную папку.

## Скачать и запустить

1. Откройте [Releases](../../releases/latest) и скачайте `Folder-Archiver-windows-x64.zip`.
2. Распакуйте архив в любое место и запустите `Folder Archiver.exe`.
3. Нажмите **Browse…**, выберите папку, затем **Start watching** и подтвердите запуск.

Программа следит за файлами, которые появляются непосредственно в выбранной папке; вложенные папки не сканируются. При закрытии окна программа скрывается в системном трее Windows и продолжает наблюдение. Дважды щёлкните значок, чтобы открыть окно. В контекстном меню значка можно запустить или остановить наблюдение, включить или выключить уведомления и выйти из программы.

## Как работает архивация

- Реагирует на события файловой системы и начинает обработку после короткой проверки стабильности файла (минимально около 20 мс).
- Обрабатывает одновременно до четырёх файлов.
- Создаёт ZIP без сжатия ради скорости, поэтому архив почти такого же размера, как исходный файл.
- Удаляет исходник только после успешного создания архива.

Фактическая скорость также зависит от Windows, диска и того, продолжает ли другая программа записывать файл.

## Сборка из исходников

Для сборки под Windows x64 установите JDK 17 или новее и выполните:

```powershell
./build.ps1
```

Portable-приложение появится в `dist/Folder Archiver/`. Пользователям собирать проект не нужно: готовый ZIP будет доступен в Releases.

## Публикация релиза

Отправьте в GitHub тег версии, например `v1.0.0`. Workflow GitHub Actions соберёт portable ZIP для Windows и добавит его к GitHub Release. Инструкции для участников проекта — в [CONTRIBUTING.md](CONTRIBUTING.md).

## Лицензия

MIT. См. [LICENSE](LICENSE).
