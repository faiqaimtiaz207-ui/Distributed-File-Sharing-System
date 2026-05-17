package Server;

import java.io.*;
import java.util.*;

/**
 * Bonus 3 – Persistent Chat History.
 * Saves and loads all public chat messages across sessions.
 */
public class ChatHistory {

    public static synchronized void save(String message) {
        // Only save actual chat messages, not server control messages
        if (message == null || message.startsWith("LOGIN") ||
                message.startsWith("AUTH") || message.startsWith("BYE") ||
                message.startsWith("UPLOAD") || message.startsWith("DOWNLOAD")) {
            return;
        }
        try (FileWriter fw = new FileWriter(Server.CHAT_HISTORY_FILE, true);
             PrintWriter pw = new PrintWriter(fw)) {
            pw.println(Encryption.decrypt(message)); // store decrypted
        } catch (IOException e) {
            System.out.println("[ChatHistory] Failed to save: " + e.getMessage());
        }
    }

    public static String load() {
        StringBuilder sb = new StringBuilder();
        File f = new File(Server.CHAT_HISTORY_FILE);
        if (!f.exists()) return "";
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            int count = 0;
            List<String> lines = new java.util.ArrayList<>();
            while ((line = br.readLine()) != null) lines.add(line);
            // Return only last 50 messages
            int start = Math.max(0, lines.size() - 50);
            for (int i = start; i < lines.size(); i++) {
                sb.append(lines.get(i)).append("\n");
                count++;
            }
        } catch (IOException e) {
            return "";
        }
        return sb.toString();
    }
}