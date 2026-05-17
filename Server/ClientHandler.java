package Server;
import java.io.*;
import java.net.*;
import java.util.*;

public class ClientHandler implements Runnable {
    private Socket socket;
    private DataInputStream dis;
    private DataOutputStream dos;
    private String username;
    private String ip;

    public ClientHandler(Socket socket) {
        this.socket = socket;
        this.ip = socket.getInetAddress().getHostAddress();
    }

    @Override
    public void run() {
        try {
            dis = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            dos = new DataOutputStream(socket.getOutputStream());

            // Authentication loop
            if (!authenticate()) {
                socket.close();
                return;
            }

            // Send welcome + chat history (Bonus 3)
            sendMessage("[SERVER] Welcome, " + username + "! Type /help for commands.");
            String history = ChatHistory.load();
            if (!history.isEmpty()) {
                sendMessage("[SERVER] --- Chat History ---\n" + history + "[SERVER] --- End of History ---");
            }

            // Notify others
            Server.onlineUsers.put(username, this);
            Server.broadcast("[SERVER] " + username + " joined the server.", username);
            Logger.log(username, "connected", ip);

            // Main message loop
            String msg;
            while ((msg = dis.readUTF()) != null) {
                msg = msg.trim();
                if (msg.isEmpty()) continue;

                // Decrypt incoming message (Bonus 2)
                msg = Encryption.decrypt(msg);

                if (msg.startsWith("/")) {
                    handleCommand(msg);
                } else {
                    String formatted = "[" + username + "]: " + msg;
                    System.out.println(formatted);
                    Logger.log(username, "said: " + msg, ip);
                    Server.broadcastAll(Encryption.encrypt(formatted));
                }
            }

        } catch (IOException e) {
            // Client disconnected
        } finally {
            disconnect();
        }
    }

    private boolean authenticate() throws IOException {
        int attempts = 0;
        while (attempts < 3) {
            sendMessage("LOGIN");
            String credentials = dis.readUTF().trim();
            String[] parts = credentials.split("\\s+", 2);
            if (parts.length == 2) {
                String user = parts[0];
                String pass = parts[1];
                if (Server.userCredentials.containsKey(user) && Server.userCredentials.get(user).equals(pass)) {
                    if (Server.onlineUsers.containsKey(user)) {
                        sendMessage("AUTH_FAIL Already logged in.");
                        attempts++;
                        continue;
                    }
                    username = user;
                    sendMessage("AUTH_OK");
                    return true;
                }
            }
            sendMessage("AUTH_FAIL Invalid credentials. Try again.");
            attempts++;
        }
        sendMessage("AUTH_FAIL Too many failed attempts. Disconnecting.");
        return false;
    }

    private void handleCommand(String cmd) throws IOException {
        String[] parts = cmd.split("\\s+", 3);
        String command = parts[0].toLowerCase();

        switch (command) {
            case "/private":
                handlePrivate(parts);
                break;
            case "/upload":
                handleUpload(parts);
                break;
            case "/download":
                handleDownload(parts);
                break;
            case "/users":
                handleUsers();
                break;
            case "/help":
                handleHelp();
                break;
            case "/exit":
                sendMessage("BYE");
                disconnect();
                break;
            default:
                sendMessage(Encryption.encrypt("[SERVER] Unknown command. Type /help."));
        }
    }

    private void handlePrivate(String[] parts) {
        if (parts.length < 3) {
            sendMessage(Encryption.encrypt("[SERVER] Usage: /private <username> <message>"));
            return;
        }
        String targetUser = parts[1];
        String message = parts[2];
        ClientHandler target = Server.onlineUsers.get(targetUser);
        if (target == null) {
            sendMessage(Encryption.encrypt("[SERVER] User not found: " + targetUser));
        } else {
            String pm = "[PM from " + username + "]: " + message;
            target.sendMessage(Encryption.encrypt(pm));
            sendMessage(Encryption.encrypt("[PM to " + targetUser + "]: " + message));
            Logger.log(username, "private message to " + targetUser, ip);
        }
    }

    private void handleUpload(String[] parts) throws IOException {
        if (parts.length < 2) {
            sendMessage(Encryption.encrypt("[SERVER] Usage: /upload <filename>"));
            return;
        }
        String filename = new File(parts[1]).getName(); // sanitize
        sendMessage("UPLOAD_READY");

        long fileSize = dis.readLong();
        if (fileSize > Server.MAX_FILE_SIZE) {
            sendMessage("UPLOAD_FAIL File exceeds 5 MB limit.");
            // Drain remaining bytes
            dis.skipBytes((int) Math.min(fileSize, Integer.MAX_VALUE));
            return;
        }

        File dest = new File(Server.SHARED_FILES_DIR + filename);
        if (dest.exists()) {
            sendMessage("UPLOAD_FAIL File already exists on server.");
            dis.skipBytes((int) fileSize);
            return;
        }

        try (FileOutputStream fos = new FileOutputStream(dest)) {
            byte[] buffer = new byte[4096];
            long remaining = fileSize;
            while (remaining > 0) {
                int read = dis.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                if (read == -1) break;
                fos.write(buffer, 0, read);
                remaining -= read;
            }
        }

        sendMessage(Encryption.encrypt("[SERVER] File '" + filename + "' uploaded successfully."));
        Server.broadcast(Encryption.encrypt("[SERVER] " + username + " uploaded '" + filename + "'."), username);
        Logger.log(username, "uploaded " + filename, ip);
    }

    private void handleDownload(String[] parts) throws IOException {
        if (parts.length < 2) {
            sendMessage(Encryption.encrypt("[SERVER] Usage: /download <filename>"));
            return;
        }
        String filename = new File(parts[1]).getName();
        File file = new File(Server.SHARED_FILES_DIR + filename);

        if (!file.exists()) {
            // Try a best-effort match: case-insensitive exact name or files that start with the given base name
            File dir = new File(Server.SHARED_FILES_DIR);
                final String base = filename;
                File[] matches = dir.listFiles((d, name) -> name.equalsIgnoreCase(base)
                    || name.toLowerCase().startsWith(base.toLowerCase()));
            if (matches != null && matches.length > 0) {
                file = matches[0];
                filename = file.getName();
            } else {
                sendMessage("DOWNLOAD_FAIL File not found: " + filename);
                return;
            }
        }

        sendMessage("DOWNLOAD_READY " + file.length());

        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = fis.read(buffer)) != -1) {
                dos.write(buffer, 0, read);
            }
            dos.flush();
        }

        Logger.log(username, "downloaded " + filename, ip);
    }

    private void handleUsers() {
        StringBuilder sb = new StringBuilder("[SERVER] Online users: ");
        sb.append(String.join(", ", Server.onlineUsers.keySet()));
        sendMessage(Encryption.encrypt(sb.toString()));
    }

    private void handleHelp() {
        String help = "[SERVER] Available commands:\n" +
                "  /private <user> <msg>  - Send private message\n" +
                "  /upload <filename>     - Upload a file\n" +
                "  /download <filename>   - Download a file\n" +
                "  /users                 - Show online users\n" +
                "  /help                  - Show this help\n" +
                "  /exit                  - Disconnect";
        sendMessage(Encryption.encrypt(help));
    }

    public void sendMessage(String msg) {
        try {
            dos.writeUTF(msg);
            dos.flush();
        } catch (IOException e) {
            // ignore
        }
    }

    private void disconnect() {
        if (username != null) {
            Server.onlineUsers.remove(username);
            Server.broadcast(Encryption.encrypt("[SERVER] " + username + " disconnected."), username);
            Logger.log(username, "disconnected", ip);
            System.out.println("[SERVER] " + username + " disconnected.");
        }
        try {
            socket.close();
        } catch (IOException e) {
            // ignore
        }
    }
}