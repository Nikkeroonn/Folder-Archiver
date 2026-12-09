import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class Main {
    private final JFrame frame = new JFrame("Folder Archiver");
    private final JTextField folderField = new JTextField();
    private final JTextArea activity = new JTextArea();
    private final JLabel status = new JLabel("Choose a folder to get started.");
    private final JButton startButton = new JButton("Start watching");
    private final JButton stopButton = new JButton("Stop");
    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile WatchService activeWatchService;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main().show());
    }

    private void show() {
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) {
                stopWatching();
                frame.dispose();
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
        frame.setVisible(true);
        log("Ready. Choose a folder to monitor.");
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
                "New files placed directly inside this folder will be archived as .zip files, then the originals will be deleted.\n\nMake sure you have a backup. Start watching?",
                "Confirm file handling", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.YES_OPTION) return;
        if (!running.compareAndSet(false, true)) return;

        startButton.setEnabled(false);
        stopButton.setEnabled(true);
        folderField.setEnabled(false);
        status.setText("Watching: " + folder);
        Thread thread = new Thread(() -> watch(folder), "folder-watcher");
        thread.setDaemon(true);
        thread.start();
    }

    private void stopWatching() {
        running.set(false);
        WatchService watcher = activeWatchService;
        if (watcher != null) {
            try { watcher.close(); } catch (IOException ignored) { }
        }
        startButton.setEnabled(true);
        stopButton.setEnabled(false);
        folderField.setEnabled(true);
        status.setText("Stopped.");
        log("Stopped watching.");
    }

    private void watch(Path folder) {
        try (WatchService watcher = FileSystems.getDefault().newWatchService()) {
            activeWatchService = watcher;
            folder.register(watcher, StandardWatchEventKinds.ENTRY_CREATE);
            log("Watching " + folder);
            while (running.get()) {
                WatchKey key = watcher.take();
                for (WatchEvent<?> event : key.pollEvents()) {
                    if (event.kind() == StandardWatchEventKinds.OVERFLOW) continue;
                    Path path = folder.resolve((Path) event.context());
                    if (Files.isDirectory(path) || isGeneratedOrTemporary(path)) continue;
                    archiveWhenReady(path);
                }
                if (!key.reset()) break;
            }
        } catch (ClosedWatchServiceException ignored) {
            // Expected when the user presses Stop.
        } catch (Exception e) {
            log("Watcher error: " + e.getMessage());
        } finally {
            activeWatchService = null;
            running.set(false);
            SwingUtilities.invokeLater(() -> {
                startButton.setEnabled(true);
                stopButton.setEnabled(false);
                folderField.setEnabled(true);
                status.setText("Stopped.");
            });
        }
    }

    private static boolean isGeneratedOrTemporary(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".zip") || name.endsWith(".tmp") || name.endsWith(".part")
                || name.endsWith(".crdownload") || name.endsWith(".download");
    }

    private void archiveWhenReady(Path source) {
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
                if (stableChecks < 2) Thread.sleep(500);
            }
            if (!running.get() || !Files.isRegularFile(source)) return;

            Path target = source.resolveSibling(source.getFileName().toString() + ".zip");
            Path temporary = target.resolveSibling(target.getFileName().toString() + ".tmp");
            try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(temporary)))) {
                zip.putNextEntry(new ZipEntry(source.getFileName().toString()));
                try (BufferedInputStream input = new BufferedInputStream(Files.newInputStream(source))) {
                    byte[] buffer = new byte[65536];
                    int count;
                    while ((count = input.read(buffer)) != -1) zip.write(buffer, 0, count);
                }
                zip.closeEntry();
            } catch (IOException e) {
                Files.deleteIfExists(temporary);
                throw e;
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, target);
            }
            try {
                Files.delete(source);
                log("Archived and removed original: " + source.getFileName());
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
