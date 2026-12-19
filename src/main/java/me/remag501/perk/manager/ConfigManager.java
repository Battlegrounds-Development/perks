package me.remag501.perk.manager;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * A YAML file in the plugin folder.
 *
 * <p>{@link #save()} always takes a snapshot of the configuration on the calling (main) thread.
 * While the owning plugin is enabled the snapshot is written on a single background thread, so
 * saves never block the server tick and are written in the order they were made. Once the plugin
 * is disabling (or when there is no owning plugin), {@code save()} first waits for pending writes
 * and then writes synchronously, so nothing is lost on shutdown.
 *
 * <p>Writes go to a temporary file that is then moved over the real one, so a crash mid-write
 * cannot leave a truncated file behind.
 */
public class ConfigManager {

    private static final long FLUSH_TIMEOUT_SECONDS = 30;

    private final Plugin plugin;
    private final Logger logger;
    private final File file;
    private final FileConfiguration config;
    private ExecutorService writer;

    public ConfigManager(Plugin plugin, String path) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.file = new File(plugin.getDataFolder(), path);

        // If the file does not exist, save the default resource
        if (!file.exists()) {
            plugin.saveResource(path, false);
        }

        // Load the configuration from the file
        this.config = YamlConfiguration.loadConfiguration(this.file);
    }

    public ConfigManager(String path) {
        this.plugin = null;
        this.logger = Logger.getLogger(ConfigManager.class.getName());
        this.file = new File(path);
        this.config = YamlConfiguration.loadConfiguration(this.file);
    }

    /**
     * Save the current configuration. See the class docs for when this is asynchronous.
     *
     * @return {@code false} only if a synchronous write failed
     */
    public boolean save() {
        String snapshot = config.saveToString();
        if (plugin != null && plugin.isEnabled()) {
            writer().execute(() -> write(snapshot));
            return true;
        }
        flush();
        return write(snapshot);
    }

    /**
     * Wait for every queued background write to finish. Safe to call more than once.
     */
    public synchronized void flush() {
        if (writer == null) {
            return;
        }
        writer.shutdown();
        try {
            if (!writer.awaitTermination(FLUSH_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                logger.warning("Timed out waiting for " + file.getName() + " to finish saving");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.warning("Interrupted while waiting for " + file.getName() + " to finish saving");
        }
        writer = null;
    }

    private synchronized ExecutorService writer() {
        if (writer == null) {
            // One thread keeps writes in order; it exits when idle so unused managers leak nothing
            ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 30, TimeUnit.SECONDS,
                    new LinkedBlockingQueue<>(), runnable -> {
                        Thread thread = new Thread(runnable, "BGSPerks-save-" + file.getName());
                        thread.setDaemon(true);
                        return thread;
                    });
            executor.allowCoreThreadTimeOut(true);
            writer = executor;
        }
        return writer;
    }

    private boolean write(String data) {
        Path target = file.toPath();
        Path temp = target.resolveSibling(file.getName() + ".tmp");
        try {
            Files.createDirectories(target.toAbsolutePath().getParent());
            Files.writeString(temp, data, StandardCharsets.UTF_8);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Could not save " + file.getName(), e);
            return false;
        }
    }

    public File getFile() {
        return this.file;
    }

    public FileConfiguration getConfig() {
        return this.config;
    }

}
