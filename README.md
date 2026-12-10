# Folder Archiver

**A lightweight Windows utility that automatically creates ZIP archives for new files in a folder.** Choose a folder once, start watching, and Folder Archiver handles new files in the background.

[Русская версия](#readme-ru)

> [!WARNING]
> **Folder Archiver deletes the original file after creating its ZIP archive.** Use a dedicated folder and test the app with copies before relying on it.

## Demo

Click the animated preview to open the full video, including audio:

[![Folder Archiver demo](assets/folder-archiver-demo.gif)](assets/folder-archiver-demo.mp4)

The demo shows folder selection and background archiving. The current app also includes a ZIP compression option in the main window before monitoring starts.

## Download

Download the latest **Windows x64 portable build** from [GitHub Releases](../../releases/latest):

**`Folder-Archiver-windows-x64.zip`**

Extract the ZIP and run **`Folder Archiver.exe`**. The Java runtime is included, so users do not need to install Java or set up a virtual machine. No installer is required.

## Quick start

1. Launch `Folder Archiver.exe`.
2. Click **Browse…** and select the folder to monitor.
3. Optionally select **Compress ZIP archives (may be smaller, slower)**. Leave it unchecked for the fastest archive creation.
4. Click **Start watching** and review the confirmation explaining that originals are deleted after archiving and showing the selected ZIP mode.
5. Place a new file directly in the selected folder. The app creates a ZIP beside it, for example `report.pdf.zip`.

The original is deleted only after the ZIP has been created successfully. The archive contains the original file under its original name (`report.pdf`).

## Background mode and notifications

- Close the window to hide Folder Archiver in the Windows system tray. Folder monitoring continues in the background.
- Double-click the tray icon to reopen the main window.
- Right-click the tray icon to start or stop monitoring, enable or disable notifications, or exit the app.
- Notifications are enabled by default. They report successful archives; activity and errors also appear in the main window.

## Processing behavior

- **Fast detection:** reacts to filesystem events and checks that a file has stopped changing before archiving it. The stability check is about 20 ms minimum; actual timing depends on Windows, storage speed, and whether another program is still writing the file.
- **Parallel work:** processes up to four files at a time.
- **Choose the ZIP size/speed tradeoff:** leave **Compress ZIP archives (may be smaller, slower)** unchecked for the fastest archive creation. Select it to spend more time compressing and potentially reduce the archive size. Files that are already compressed may not get smaller. The option is chosen before monitoring starts and is off by default.
- **Top-level files only:** the app watches files placed directly in the selected folder. It does not scan existing files or nested folders.
- **Safe completion order:** the source is removed only after the archive has been written successfully.

## Build from source

Building is only needed for development. End users can use the portable release above.

Requirements: Windows x64 and JDK 17 or newer. From PowerShell in the repository folder, run:

```powershell
./build.ps1
```

The portable application is created in `dist/Folder Archiver/`. To create the downloadable ZIP manually:

```powershell
Compress-Archive -Path 'dist/Folder Archiver' `
  -DestinationPath 'Folder-Archiver-windows-x64.zip' -Force
```

## Releases

Push a version tag such as `v1.0.0`. GitHub Actions builds the Windows portable ZIP and attaches it to a GitHub Release. See [CONTRIBUTING.md](CONTRIBUTING.md) for development and contribution guidance.

## License

Folder Archiver is open source under the [MIT License](LICENSE).

---

<a id="readme-ru"></a>

# Folder Archiver — Русский

**Небольшая утилита для Windows, которая автоматически создаёт ZIP-архивы новых файлов в выбранной папке.** Выберите папку, запустите наблюдение — дальше программа работает в фоне.

[English version](#folder-archiver)

Полная демонстрация со звуком: [открыть видео](assets/folder-archiver-demo.mp4). Анимированный предпросмотр находится в английском разделе выше.

В видео показаны выбор папки и фоновая архивация. В текущей версии также можно выбрать режим сжатия ZIP в главном окне перед запуском наблюдения.

> [!WARNING]
> **После создания ZIP программа удаляет исходный файл.** Используйте отдельную папку и сначала проверьте работу программы на копиях файлов.

## Скачать

Скачайте последнюю **portable-сборку для Windows x64** со страницы [GitHub Releases](../../releases/latest):

**`Folder-Archiver-windows-x64.zip`**

Распакуйте архив и запустите **`Folder Archiver.exe`**. Среда Java уже включена: пользователю не нужно устанавливать Java или настраивать виртуальную машину. Установщик не требуется.

## Быстрый запуск

1. Запустите `Folder Archiver.exe`.
2. Нажмите **Browse…** и выберите папку для наблюдения.
3. Если хотите попробовать уменьшить размер архива, включите **Compress ZIP archives (may be smaller, slower)**. Для максимальной скорости оставьте флажок снятым.
4. Нажмите **Start watching** и прочитайте подтверждение: оно покажет режим ZIP и напомнит, что исходный файл будет удалён.
5. Поместите новый файл непосредственно в выбранную папку. Рядом появится ZIP, например `report.pdf.zip`.

Исходник удаляется только после успешного создания ZIP. Внутри архива файл сохранит исходное имя (`report.pdf`).

## Фоновый режим и уведомления

- Закройте окно, чтобы скрыть программу в системном трее Windows. Наблюдение за папкой продолжится в фоне.
- Дважды щёлкните значок в трее, чтобы снова открыть окно.
- В контекстном меню значка можно запустить или остановить наблюдение, включить или выключить уведомления либо полностью закрыть программу.
- Уведомления включены по умолчанию. Они сообщают об успешной архивации; ход работы и ошибки также отображаются в главном окне.

## Как обрабатываются файлы

- **Быстрое обнаружение:** программа реагирует на события файловой системы и проверяет, что файл перестал изменяться. Минимальная проверка занимает около 20 мс; фактическая скорость зависит от Windows, диска и того, продолжает ли другая программа записывать файл.
- **Параллельная работа:** одновременно обрабатывается до четырёх файлов.
- **Выбор скорости и сжатия ZIP:** оставьте флажок **Compress ZIP archives (may be smaller, slower)** снятым для максимальной скорости. Включите его, чтобы тратить больше времени на сжатие и потенциально уменьшить размер архива. Уже сжатые файлы могут не стать меньше. Режим выбирается перед запуском наблюдения; по умолчанию сжатие выключено.
- **Только выбранная папка:** обрабатываются новые файлы, добавленные непосредственно в неё. Существующие файлы и вложенные папки программа не сканирует.
- **Порядок обработки:** исходник удаляется только после успешной записи архива.

## Сборка из исходников

Сборка нужна только для разработки; обычному пользователю достаточно скачать portable-версию выше.

Требования: Windows x64 и JDK 17 или новее. Откройте PowerShell в папке проекта и выполните:

```powershell
./build.ps1
```

Готовое portable-приложение появится в `dist/Folder Archiver/`. Чтобы вручную создать ZIP для скачивания:

```powershell
Compress-Archive -Path 'dist/Folder Archiver' `
  -DestinationPath 'Folder-Archiver-windows-x64.zip' -Force
```

## Релизы

Отправьте в GitHub тег версии, например `v1.0.0`. GitHub Actions соберёт portable ZIP для Windows и приложит его к GitHub Release. Инструкции по разработке и участию в проекте находятся в [CONTRIBUTING.md](CONTRIBUTING.md).

## Лицензия

Folder Archiver — открытый проект под лицензией [MIT](LICENSE).
