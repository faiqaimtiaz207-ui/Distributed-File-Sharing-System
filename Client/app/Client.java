package app;

import java.io.*;
import java.net.*;

/**
 * Console-based client (no GUI). Works standalone.
 * The GUI client (ClientGUI.java) extends this logic with Swing.
 */
public class Client {
    protected static final String SERVER_HOST = "localhost";
    protected static final int SERVER_PORT = 9999;
    protected static final String DOWNLOAD_DIR = "Downloads/";

    protected DataInputStream dis;
    protected DataOutputStream dos;
    protected Socket socket;
    protected String username;
    protected volatile boolean running = true;

    public static void main(String[] args) throws IOException {
        new Client().start();
    }

    public void start() throws IOException {
        new File(DOWNLOAD_DIR).mkdirs();
        socket = new Socket(SERVER_HOST, SERVER_PORT);
        dis = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        dos = new DataOutputStream(socket.getOutputStream());

        System.out.println("[CLIENT] Connected to server.");

        // Authentication
        if (!doAuthenticate()) {
            System.out.println("[CLIENT] Authentication failed. Exiting.");
            socket.close();
            return;
        }

        // Start listener thread
        Thread listener = new Thread(this::listenToServer);
        listener.setDaemon(true);
        listener.start();

        // Read user input
        BufferedReader consoleReader = new BufferedReader(new InputStreamReader(System.in));
        String line;
        while (running && (line = consoleReader.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) continue;

            if (line.startsWith("/upload ")) {
                String filename = line.substring(8).trim();
                sendFile(filename);
            } else if (line.startsWith("/download ")) {
                String filename = line.substring(10).trim();
                dos.writeUTF(Encryption.encrypt("/download " + filename));
                dos.flush();
                receiveFile(filename);
            } else {
                dos.writeUTF(Encryption.encrypt(line));
                dos.flush();
                if (line.equals("/exit")) break;
            }
        }

        socket.close();
    }

    protected boolean doAuthenticate() throws IOException {
        String response = dis.readUTF();
        if (!response.equals("LOGIN")) return false;

        BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
        for (int i = 0; i < 3; i++) {
            System.out.print("Username: ");
            String user = br.readLine().trim();
            System.out.print("Password: ");
            String pass = br.readLine().trim();
            dos.writeUTF(user + " " + pass);
            dos.flush();

            String reply = dis.readUTF();
            if (reply.equals("AUTH_OK")) {
                username = user;
                System.out.println("[CLIENT] Authenticated as: " + username);
                return true;
            } else {
                System.out.println("[CLIENT] " + reply.replace("AUTH_FAIL ", ""));
                if (reply.contains("Disconnecting")) return false;
                // Read next LOGIN prompt
                String next = dis.readUTF();
                if (!next.equals("LOGIN")) return false;
            }
        }
        return false;
    }

    protected void listenToServer() {
        try {
            while (running) {
                String msg = dis.readUTF();
                if (msg.equals("BYE")) {
                    System.out.println("[SERVER] Disconnected.");
                    running = false;
                    break;
                }
                if (msg.startsWith("DOWNLOAD_READY ")) {
                    // Handled in sendCommand; but in case it races, skip
                    continue;
                }
                if (msg.startsWith("DOWNLOAD_FAIL")) {
                    System.out.println("[SERVER] " + msg.replace("DOWNLOAD_FAIL ", ""));
                    continue;
                }
                // Decrypt and print
                System.out.println(Encryption.decrypt(msg));
            }
        } catch (IOException e) {
            if (running) System.out.println("[CLIENT] Disconnected from server.");
            running = false;
        }
    }

    protected void sendFile(String filepath) throws IOException {
        File file = new File(filepath);
        if (!file.exists()) {
            System.out.println("[CLIENT] File not found: " + filepath);
            return;
        }
        if (file.length() > 5 * 1024 * 1024) {
            System.out.println("[CLIENT] File exceeds 5 MB limit.");
            return;
        }

        String filename = file.getName();
        dos.writeUTF(Encryption.encrypt("/upload " + filename));
        dos.flush();

        // Wait for UPLOAD_READY
        String response = dis.readUTF();
        if (!response.equals("UPLOAD_READY")) {
            System.out.println("[SERVER] " + response);
            return;
        }

        dos.writeLong(file.length());
        dos.flush();

        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = fis.read(buffer)) != -1) {
                dos.write(buffer, 0, read);
            }
            dos.flush();
        }

        // Read result
        String result = dis.readUTF();
        System.out.println(Encryption.decrypt(result));
    }

    protected void receiveFile(String filename) throws IOException {
        // The server will send DOWNLOAD_READY <size> or DOWNLOAD_FAIL
        // We need to read it here (blocking), not in the listener thread.
        // To avoid a race, we pause the listener and read directly.
        String header = dis.readUTF();
        if (header.startsWith("DOWNLOAD_FAIL")) {
            System.out.println("[SERVER] " + header.replace("DOWNLOAD_FAIL ", ""));
            return;
        }
        if (!header.startsWith("DOWNLOAD_READY")) {
            System.out.println("[CLIENT] Unexpected response: " + header);
            return;
        }

        long fileSize = Long.parseLong(header.split(" ")[1]);
        File dest = new File(DOWNLOAD_DIR + filename);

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
        System.out.println("[CLIENT] File downloaded: " + dest.getAbsolutePath());
    }
}