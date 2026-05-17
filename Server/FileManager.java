package Server;

import java.io.*;
import java.util.*;

/**
 * Utility class for server-side file management.
 */
public class FileManager {

    /**
     * Returns a list of all files available in the shared directory.
     */
    public static List<String> listSharedFiles() {
        File dir = new File(Server.SHARED_FILES_DIR);
        List<String> files = new ArrayList<>();
        if (dir.exists() && dir.isDirectory()) {
            for (File f : Objects.requireNonNull(dir.listFiles())) {
                if (f.isFile()) {
                    files.add(f.getName() + " (" + formatSize(f.length()) + ")");
                }
            }
        }
        return files;
    }

    /**
     * Returns true if a file with this name exists in the shared directory.
     */
    public static boolean fileExists(String filename) {
        return new File(Server.SHARED_FILES_DIR + filename).exists();
    }

    /**
     * Deletes a file from the shared directory. Returns true on success.
     */
    public static boolean deleteFile(String filename) {
        return new File(Server.SHARED_FILES_DIR + filename).delete();
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
    }
}