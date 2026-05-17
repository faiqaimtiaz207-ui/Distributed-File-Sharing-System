package Server;

import java.io.*;
import java.time.*;
import java.time.format.*;

/**
 * Handles server-side logging to server_log.txt (Part F).
 */
public class Logger {
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static synchronized void log(String username, String action, String ipAddress) {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String entry = "[" + timestamp + "] " + username + " | " + action + " | " + ipAddress;
        System.out.println("[LOG] " + entry);
        try (FileWriter fw = new FileWriter(Server.LOG_FILE, true);
             PrintWriter pw = new PrintWriter(fw)) {
            pw.println(entry);
        } catch (IOException e) {
            System.out.println("[Logger] Failed to write log: " + e.getMessage());
        }
    }
}