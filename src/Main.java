import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.Set;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class Main {
    private final JFrame frame = new JFrame("Folder Archiver");
    private final JTextField folderField = new JTextField();
    private final JTextArea activity = new JTextArea();
    private final JLabel status = new JLabel("Choose a folder to get started.");
    private final JButton startButton = new JButton("Start watching");
    private final JButton stopButton = new JButton("Stop");
    private final JCheckBox compressArchivesCheckBox = new JCheckBox(
            "Compress ZIP archives (may be smaller, slower)", false);
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Set<Path> queuedFiles = ConcurrentHashMap.newKeySet();
    private volatile WatchService activeWatchService;
    private volatile ExecutorService archiveExecutor;
    private TrayIcon trayIcon;
    private MenuItem trayStartItem;
    private MenuItem trayStopItem;
    private CheckboxMenuItem trayNotificationsItem;
    private volatile boolean notificationsEnabled = true;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main().show());
    }

    private void show() {
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) {
                frame.setVisible(false);
                notifyUser("Folder Archiver", "Still running in the system tray.");
            }
        });
        frame.setMinimumSize(new Dimension(620, 390));
        frame.setSize(700, 470);
        frame.setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(new EmptyBorder(18, 18, 18, 18));
        root.add(new JLabel("Choose a folder. New files placed directly inside it will be zipped; after a successful archive, the original is deleted."), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        JPanel chooseRow = new JPanel(new BorderLayout(8, 0));
        folderField.setEditable(false);
        JButton browseButton = new JButton("Browse…");
        browseButton.addActionListener(e -> chooseFolder());
        chooseRow.add(folderField, BorderLayout.CENTER);
        chooseRow.add(browseButton, BorderLayout.EAST);
        center.add(chooseRow, BorderLayout.NORTH);
        compressArchivesCheckBox.setToolTipText(
                "Compression may reduce ZIP size but takes longer; already-compressed files may not get smaller.");
        center.add(compressArchivesCheckBox, BorderLayout.SOUTH);

        activity.setEditable(false);
        activity.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        center.add(new JScrollPane(activity), BorderLayout.CENTER);
        root.add(center, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(8, 8));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        stopButton.setEnabled(false);
        startButton.addActionListener(e -> startWatching());
        stopButton.addActionListener(e -> stopWatching());
        buttons.add(startButton);
        buttons.add(stopButton);
        bottom.add(status, BorderLayout.CENTER);
        bottom.add(buttons, BorderLayout.EAST);
        root.add(bottom, BorderLayout.SOUTH);

        frame.setContentPane(root);
        installTrayIcon();
        frame.setVisible(true);
        log("Ready. Choose a folder to monitor.");
    }

    private void installTrayIcon() {
        if (!SystemTray.isSupported()) {
            log("System tray is unavailable. Closing the window will exit the app.");
            frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
            return;
        }

        PopupMenu menu = new PopupMenu();
        MenuItem openItem = new MenuItem("Open Folder Archiver");
        openItem.addActionListener(e -> showWindow());
        trayStartItem = new MenuItem("Start watching");
        trayStartItem.addActionListener(e -> {
            showWindow();
            startWatching();
        });
        trayStopItem = new MenuItem("Stop watching");
        trayStopItem.setEnabled(false);
        trayStopItem.addActionListener(e -> stopWatching());
        trayNotificationsItem = new CheckboxMenuItem("Show notifications", notificationsEnabled);
        trayNotificationsItem.addItemListener(e -> notificationsEnabled = trayNotificationsItem.getState());
        MenuItem exitItem = new MenuItem("Exit");
        exitItem.addActionListener(e -> {
            stopWatching();
            if (trayIcon != null) SystemTray.getSystemTray().remove(trayIcon);
            frame.dispose();
        });
        menu.add(openItem);
        menu.addSeparator();
        menu.add(trayStartItem);
        menu.add(trayStopItem);
        menu.addSeparator();
        menu.add(trayNotificationsItem);
        menu.addSeparator();
        menu.add(exitItem);

        trayIcon = new TrayIcon(createTrayImage(), "Folder Archiver", menu);
        trayIcon.setImageAutoSize(true);
        trayIcon.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() >= 2 && e.getButton() == MouseEvent.BUTTON1) showWindow();
            }
        });
        try {
            SystemTray.getSystemTray().add(trayIcon);
        } catch (AWTException e) {
            trayIcon = null;
            log("Could not add the system tray icon: " + e.getMessage());
            frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        }
    }

    private static Image createTrayImage() {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(40, 105, 190));
        g.fillRoundRect(2, 2, 28, 28, 7, 7);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        FontMetrics metrics = g.getFontMetrics();
        String text = "FA";
        g.drawString(text, (32 - metrics.stringWidth(text)) / 2, 21);
        g.dispose();
        return image;
    }

    private void showWindow() {
        SwingUtilities.invokeLater(() -> {
            frame.setVisible(true);
            frame.setExtendedState(Frame.NORMAL);
            frame.toFront();
            frame.requestFocus();
        });
    }

    private void updateTrayItems(boolean watching) {
        if (trayStartItem != null) trayStartItem.setEnabled(!watching);
        if (trayStopItem != null) trayStopItem.setEnabled(watching);
    }

    private void notifyUser(String title, String message) {
        if (notificationsEnabled && trayIcon != null) {
            trayIcon.displayMessage(title, message, TrayIcon.MessageType.INFO);
        }
    }

    private void chooseFolder() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose the folder to monitor");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setAcceptAllFileFilterUsed(false);
        if (!folderField.getText().isBlank()) chooser.setCurrentDirectory(Path.of(folderField.getText()).toFile());
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            folderField.setText(chooser.getSelectedFile().toPath().toAbsolutePath().normalize().toString());
        }
    }

    private void startWatching() {
        String selected = folderField.getText().trim();
        if (selected.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Choose a folder first.", "Folder required", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Path folder = Path.of(selected);
        if (!Files.isDirectory(folder)) {
            JOptionPane.showMessageDialog(frame, "That folder no longer exists. Please choose another folder.", "Folder not found", JOptionPane.ERROR_MESSAGE);
            return;
        }
        int answer = JOptionPane.showConfirmDialog(frame,
                "New files placed directly inside this folder will be archived as .zip files, then the originals will be deleted.\n\n"
                        + (compressArchivesCheckBox.isSelected()
                        ? "ZIP compression is on: archives may be smaller and take longer to create.\n\n"
                        : "ZIP compression is off: archives are created faster but are larger.\n\n")
                        + "Make sure you have a backup. Start watching?",
                "Confirm file handling", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.YES_OPTION) return;
        if (!running.compareAndSet(false, true)) return;

        startButton.setEnabled(false);
        stopButton.setEnabled(true);
        updateTrayItems(true);
        folderField.setEnabled(false);
        compressArchivesCheckBox.setEnabled(false);
        boolean compressArchives = compressArchivesCheckBox.isSelected();
        status.setText("Watching: " + folder);
        Thread thread = new Thread(() -> watch(folder, compressArchives), "folder-watcher");
        thread.setDaemon(true);
        thread.start();
    }

    private void stopWatching() {
        running.set(false);
        WatchService watcher = activeWatchService;
        if (watcher != null) {
            try { watcher.close(); } catch (IOException ignored) { }
        }
        ExecutorService workers = archiveExecutor;
        if (workers != null) workers.shutdownNow();
        startButton.setEnabled(watcher == null);
        stopButton.setEnabled(false);
        if (watcher == null) updateTrayItems(false);
        folderField.setEnabled(true);
        compressArchivesCheckBox.setEnabled(true);
        status.setText("Stopped.");
        log("Stopped watching.");
    }

    private void watch(Path folder, boolean compressArchives) {
        int workerCount = Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors()));
        ExecutorService workers = Executors.newFixedThreadPool(workerCount, task -> {
            Thread thread = new Thread(task, "file-archiver");
            thread.setDaemon(true);
            return thread;
        });
        archiveExecutor = workers;
        try (WatchService watcher = FileSystems.getDefault().newWatchService()) {
            activeWatchService = watcher;
            folder.register(watcher, StandardWatchEventKinds.ENTRY_CREATE);
            log("Watching " + folder + (compressArchives
                    ? " (ZIP compression enabled)"
                    : " (ZIP compression disabled)"));
            while (running.get()) {
                WatchKey key = watcher.take();
                for (WatchEvent<?> event : key.pollEvents()) {
                    if (event.kind() == StandardWatchEventKinds.OVERFLOW) continue;
                    Path path = folder.resolve((Path) event.context());
                    if (Files.isDirectory(path) || isGeneratedOrTemporary(path)) continue;
                    Path normalized = path.toAbsolutePath().normalize();
                    if (!queuedFiles.add(normalized)) continue;
                    try {
                        workers.execute(() -> {
                            try {
                                archiveWhenReady(normalized, compressArchives);
                            } finally {
                                queuedFiles.remove(normalized);
                            }
                        });
                    } catch (RuntimeException e) {
                        queuedFiles.remove(normalized);
                        if (running.get()) log("Could not queue " + normalized.getFileName() + ": " + e.getMessage());
                    }
                }
                if (!key.reset()) break;
            }
        } catch (ClosedWatchServiceException ignored) {
            // Expected when the user presses Stop.
        } catch (Exception e) {
            log("Watcher error: " + e.getMessage());
        } finally {
            workers.shutdownNow();
            try {
                workers.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            archiveExecutor = null;
            queuedFiles.clear();
            activeWatchService = null;
            running.set(false);
            SwingUtilities.invokeLater(() -> {
                startButton.setEnabled(true);
                stopButton.setEnabled(false);
                updateTrayItems(false);
                folderField.setEnabled(true);
                compressArchivesCheckBox.setEnabled(true);
                status.setText("Stopped.");
            });
        }
    }

    private static boolean isGeneratedOrTemporary(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".zip") || name.endsWith(".tmp") || name.endsWith(".part")
                || name.endsWith(".crdownload") || name.endsWith(".download");
    }

    private void archiveWhenReady(Path source, boolean compressArchives) {
        try {
            BasicFileAttributes previous = null;
            int stableChecks = 0;
            while (running.get() && stableChecks < 2) {
                if (!Files.exists(source)) return;
                BasicFileAttributes current = Files.readAttributes(source, BasicFileAttributes.class);
                if (previous != null && current.size() == previous.size()
                        && current.lastModifiedTime().equals(previous.lastModifiedTime())) stableChecks++;
                else stableChecks = 0;
                previous = current;
                if (stableChecks < 2) Thread.sleep(10);
            }
            if (!running.get() || !Files.isRegularFile(source)) return;

            Path target = source.resolveSibling(source.getFileName().toString() + ".zip");
            Path temporary = target.resolveSibling(target.getFileName().toString() + ".tmp");
            boolean cancelled = false;
            try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(temporary), 262144))) {
                zip.setLevel(compressArchives ? Deflater.BEST_SPEED : Deflater.NO_COMPRESSION);
                zip.putNextEntry(new ZipEntry(source.getFileName().toString()));
                try (BufferedInputStream input = new BufferedInputStream(Files.newInputStream(source), 1048576)) {
                    byte[] buffer = new byte[1048576];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        if (!running.get() || Thread.currentThread().isInterrupted()) {
                            cancelled = true;
                            break;
                        }
                        zip.write(buffer, 0, count);
                    }
                }
                if (!cancelled) zip.closeEntry();
            } catch (IOException e) {
                Files.deleteIfExists(temporary);
                throw e;
            }
            if (cancelled || !running.get()) {
                Files.deleteIfExists(temporary);
                return;
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, target);
            }
            try {
                Files.delete(source);
                log("Archived and removed original: " + source.getFileName());
                notifyUser("Folder Archiver", "Archived " + source.getFileName());
            } catch (IOException e) {
                log("Archive created, but original could not be deleted: " + source.getFileName());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            log("Could not archive " + source.getFileName() + ": " + e.getMessage());
        }
    }

    private void log(String message) {
        SwingUtilities.invokeLater(() -> {
            activity.append("[" + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "] " + message + "\n");
            activity.setCaretPosition(activity.getDocument().getLength());
        });
    }
}
