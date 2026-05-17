package Server;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class Server {
    public static final int PORT = 9999;
    public static final String USERS_FILE = "users.txt";
    public static final String BASE_DIR = System.getProperty("user.dir");
    public static final String SHARED_FILES_DIR = BASE_DIR + File.separator + "SharedFiles" + File.separator;
    public static final String LOG_DIR = BASE_DIR + File.separator + "Logs" + File.separator;
    public static final String LOG_FILE = LOG_DIR + "server_log.txt";
    public static final String CHAT_HISTORY_FILE = LOG_DIR + "chat_history.txt";
    public static final long MAX_FILE_SIZE = 5 * 1024 * 1024; // 5 MB

    // username -> ClientHandler
    public static final ConcurrentHashMap<String, ClientHandler> onlineUsers = new ConcurrentHashMap<>();
    // username -> password
    public static final HashMap<String, String> userCredentials = new HashMap<>();

    public static void main(String[] args) throws IOException {
        // Ensure directories exist
        new File(SHARED_FILES_DIR).mkdirs();
        new File(LOG_DIR).mkdirs();

        loadUsers();

        ServerSocket serverSocket = new ServerSocket(PORT);
        System.out.println("[SERVER] Started on port " + PORT);
        Logger.log("SERVER", "Server started on port " + PORT, "localhost");

        while (true) {
            Socket clientSocket = serverSocket.accept();
            System.out.println("[SERVER] New connection: " + clientSocket.getInetAddress().getHostAddress());
            new Thread(new ClientHandler(clientSocket)).start();
        }
    }

    private static void loadUsers() {
        try (BufferedReader br = new BufferedReader(new FileReader(USERS_FILE))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] parts = line.split("\\s+", 2);
                if (parts.length == 2) {
                    userCredentials.put(parts[0], parts[1]);
                }
            }
            System.out.println("[SERVER] Loaded " + userCredentials.size() + " users.");
        } catch (IOException e) {
            System.out.println("[SERVER] Could not load users.txt: " + e.getMessage());
        }
    }

    public static void broadcast(String message, String excludeUser) {
        for (Map.Entry<String, ClientHandler> entry : onlineUsers.entrySet()) {
            if (!entry.getKey().equals(excludeUser)) {
                entry.getValue().sendMessage(message);
            }
        }
        // Save to chat history (Bonus 3)
        ChatHistory.save(message);
    }

    public static void broadcastAll(String message) {
        broadcast(message, null);
    }
}