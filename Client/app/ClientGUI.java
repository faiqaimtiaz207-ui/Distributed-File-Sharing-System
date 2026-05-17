package app;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.awt.RenderingHints;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/**
 * Bonus 1 – GUI Client using Java Swing.
 * Run this instead of Client.java for a graphical interface.
 */
public class ClientGUI extends JFrame {
    private JTextArea chatArea;
    private JTextField inputField;
    private JButton sendButton, uploadButton, downloadButton;
    private JLabel statusLabel;
    private JLabel welcomeLabel;
    private JList<String> userList;
    private DefaultListModel<String> userListModel;

    private final Object protocolLock = new Object();
    private volatile boolean pauseReader = false;
    private final BlockingQueue<String> responseQueue = new ArrayBlockingQueue<>(1);

    private DataInputStream dis;
    private DataOutputStream dos;
    private Socket socket;
    private String username;
    private volatile boolean running = false;

    private static final String SERVER_HOST = "localhost";
    private static final int SERVER_PORT = 9999;
    private static final String DOWNLOAD_DIR = "Downloads/";

    public ClientGUI() {
        super("CN Chat System");
        new File(DOWNLOAD_DIR).mkdirs();
        buildUI();
        setVisible(true);
        connectToServer();
    }

    private void buildUI() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(950, 650);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));
        getRootPane().setBorder(new EmptyBorder(10, 10, 10, 10));
        // overall window background (magenta theme)
        getContentPane().setBackground(new Color(224, 81, 148));

        // ── Top bar ──────────────────────────────────────────
        JPanel topBar = new JPanel(new BorderLayout(8, 8));
        topBar.setBackground(new Color(224, 81, 148));
        topBar.setOpaque(true);

        JLabel title = new JLabel("CN Distributed Chat & File System");
        title.setFont(new Font("SansSerif", Font.BOLD, 20));
        title.setForeground(Color.WHITE);

        welcomeLabel = new JLabel("Welcome! Please login to continue.");
        welcomeLabel.setFont(new Font("SansSerif", Font.PLAIN, 14));
        welcomeLabel.setForeground(new Color(201, 217, 255));

        JPanel titlePanel = new JPanel(new GridLayout(2, 1, 0, 4));
        titlePanel.setOpaque(false);
        titlePanel.add(title);
        titlePanel.add(welcomeLabel);

        statusLabel = new JLabel("Connecting...");
        statusLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        statusLabel.setForeground(new Color(201, 217, 255));
        statusLabel.setHorizontalAlignment(SwingConstants.RIGHT);

        topBar.add(titlePanel, BorderLayout.WEST);
        topBar.add(statusLabel, BorderLayout.EAST);
        topBar.setBorder(new MatteBorder(0, 0, 2, 0, new Color(194, 74, 144)));
        add(topBar, BorderLayout.NORTH);

        // ── Chat area (center) ───────────────────────────────
        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatArea.setFont(new Font("Monospaced", Font.PLAIN, 13));
        // lighter magenta background for chat
        chatArea.setBackground(new Color(247, 201, 222));
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatArea.setBorder(new EmptyBorder(10, 10, 10, 10));
        JScrollPane chatScroll = new JScrollPane(chatArea);
        chatScroll.setBorder(new CompoundBorder(new LineBorder(new Color(194, 74, 144), 1), new EmptyBorder(6, 6, 6, 6)));

        // ── User list (right) ────────────────────────────────
        userListModel = new DefaultListModel<>();
        userList = new JList<>(userListModel);
        userList.setFont(new Font("SansSerif", Font.PLAIN, 12));
        // match user list to theme
        userList.setBackground(new Color(247, 201, 222));
        userList.setSelectionBackground(new Color(224, 81, 148));
        userList.setSelectionForeground(Color.WHITE);
        userList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                label.setOpaque(true);
                if (username != null && username.equals(value.toString())) {
                    label.setFont(label.getFont().deriveFont(Font.BOLD));
                    label.setBackground(new Color(214, 114, 173));
                    label.setForeground(Color.WHITE);
                }
                return label;
            }
        });
        JScrollPane userScroll = new JScrollPane(userList);
        userScroll.setPreferredSize(new Dimension(180, 0));
        userScroll.setBorder(new CompoundBorder(new LineBorder(new Color(194, 74, 144), 1), new EmptyBorder(6, 6, 6, 6)));

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, chatScroll, userScroll);
        splitPane.setResizeWeight(0.82);
        add(splitPane, BorderLayout.CENTER);

        // ── Input panel (bottom) ─────────────────────────────
        JPanel inputPanel = new JPanel(new BorderLayout(6, 0));
        inputField = new JTextField();
        inputField.setFont(new Font("Monospaced", Font.PLAIN, 13));
        inputField.setToolTipText("Type a message or command (e.g. /help)");

        sendButton = new JButton("Send");
        uploadButton = new JButton("Upload File");
        downloadButton = new JButton("Download File");

        styleButton(sendButton, new Color(107, 64, 60)); // brown
        styleButton(uploadButton, new Color(0x71, 0xBC, 0x68)); // darker green
        styleButton(downloadButton, new Color(255, 133, 122)); // orange

        JPanel btnPanel = new JPanel(new GridLayout(1, 3, 4, 0));
        btnPanel.add(uploadButton);
        btnPanel.add(downloadButton);
        btnPanel.add(sendButton);

        inputPanel.add(inputField, BorderLayout.CENTER);
        inputPanel.add(btnPanel, BorderLayout.EAST);
        inputPanel.setBorder(new EmptyBorder(6, 0, 0, 0));
        add(inputPanel, BorderLayout.SOUTH);

        // ── Action listeners ─────────────────────────────────
        sendButton.addActionListener(e -> sendMessage());
        inputField.addActionListener(e -> sendMessage());

        uploadButton.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                File file = fc.getSelectedFile();
                new Thread(() -> sendFile(file)).start();
            }
        });

        downloadButton.addActionListener(e -> {
            String fname = JOptionPane.showInputDialog(this, "Enter filename to download:");
            if (fname != null && !fname.trim().isEmpty()) {
                new Thread(() -> {
                    try {
                        sendProtocolCommand("/download " + fname.trim());
                        downloadFile(fname.trim());
                    } catch (IOException ex) {
                        appendChat("[SYSTEM] Download failed: " + ex.getMessage() + "\n");
                    }
                }).start();
            }
        });

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                sendCommand("/exit");
            }
        });
    }

    private void styleButton(JButton btn, Color color) {
        btn.setBackground(color);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setFont(new Font("SansSerif", Font.BOLD, 12));
        btn.setBorder(new EmptyBorder(8, 14, 8, 14));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private Icon createPinkLoginIcon() {
        int size = 48;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(224, 81, 148));
        g.fillOval(0, 0, size, size);
        g.setFont(new Font("SansSerif", Font.BOLD, 28));
        g.setColor(Color.WHITE);
        FontMetrics fm = g.getFontMetrics();
        String text = "?";
        int tx = (size - fm.stringWidth(text)) / 2;
        int ty = ((size - fm.getHeight()) / 2) + fm.getAscent();
        g.drawString(text, tx, ty);
        g.dispose();
        return new ImageIcon(img);
    }

    private void connectToServer() {
        new Thread(() -> {
            try {
                socket = new Socket(SERVER_HOST, SERVER_PORT);
                dis = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
                dos = new DataOutputStream(socket.getOutputStream());
                appendChat("[SYSTEM] Connected to server.\n");
                if (authenticate()) {
                    setWelcomeUser(username);
                    setStatus("Connected", new Color(0, 150, 0));
                    running = true;
                    new Thread(this::listenToServer).start();
                } else {
                    setStatus("Authentication failed.", Color.RED);
                    appendChat("[SYSTEM] Authentication failed.\n");
                }
            } catch (IOException e) {
                appendChat("[SYSTEM] Cannot connect to server: " + e.getMessage() + "\n");
                setStatus("Disconnected", Color.RED);
            }
        }).start();
    }

    private boolean authenticate() throws IOException {
        String response = dis.readUTF();
        if (!response.equals("LOGIN")) return false;

        for (int i = 0; i < 3; i++) {
            JPanel panel = new JPanel(new GridLayout(2, 2, 4, 4));
            JTextField userField = new JTextField();
            JPasswordField passField = new JPasswordField();
            panel.add(new JLabel("Username:"));
            panel.add(userField);
            panel.add(new JLabel("Password:"));
            panel.add(passField);

            Icon loginIcon = createPinkLoginIcon();
            int result = JOptionPane.showConfirmDialog(this, panel,
                    "Login (Attempt " + (i + 1) + "/3)", JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.QUESTION_MESSAGE, loginIcon);

            if (result != JOptionPane.OK_OPTION) {
                socket.close();
                return false;
            }

            String user = userField.getText().trim();
            String pass = new String(passField.getPassword());
            if (user.isEmpty() || pass.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please enter both username and password.",
                        "Login Required", JOptionPane.WARNING_MESSAGE, loginIcon);
                i--;
                continue;
            }

            dos.writeUTF(user + " " + pass);
            dos.flush();

            String reply = dis.readUTF();
            if (reply.equals("AUTH_OK")) {
                username = user;
                return true;
            } else {
                String errMsg = reply.replace("AUTH_FAIL ", "");
                JOptionPane.showMessageDialog(this, errMsg, "Login Failed",
                        JOptionPane.ERROR_MESSAGE, loginIcon);
                if (reply.contains("Disconnecting")) return false;
                String next = dis.readUTF();
                if (!next.equals("LOGIN")) return false;
            }
        }
        return false;
    }

    private void listenToServer() {
        try {
            while (running) {
                String msg = dis.readUTF();
                if (msg.equals("BYE")) {
                    appendChat("[SERVER] Disconnected.\n");
                    running = false;
                    setStatus("Disconnected", Color.RED);
                    break;
                }
                if (msg.startsWith("DOWNLOAD_READY") || msg.startsWith("DOWNLOAD_FAIL") ||
                        msg.startsWith("UPLOAD_READY") || msg.startsWith("UPLOAD_FAIL")) {
                    if (pauseReader) {
                        responseQueue.offer(msg);
                    }
                    if (msg.startsWith("DOWNLOAD_READY")) {
                        synchronized (protocolLock) {
                            while (pauseReader) {
                                try {
                                    protocolLock.wait();
                                } catch (InterruptedException ie) {
                                    Thread.currentThread().interrupt();
                                    break;
                                }
                            }
                        }
                    }
                    continue;
                }
                String plain = Encryption.decrypt(msg);
                appendChat(plain + "\n");

                // Update user list if it's a /users response
                if (plain.startsWith("[SERVER] Online users:")) {
                    String[] parts = plain.replace("[SERVER] Online users:", "").trim().split(",");
                    SwingUtilities.invokeLater(() -> {
                        userListModel.clear();
                        for (String u : parts) {
                            String trimmed = u.trim();
                            if (!trimmed.isEmpty()) userListModel.addElement(trimmed);
                        }
                    });
                }
            }
        } catch (IOException e) {
            if (running) {
                appendChat("[SYSTEM] Connection lost.\n");
                setStatus("Disconnected", Color.RED);
            }
            running = false;
        }
    }

    private void sendMessage() {
        if (!running) return;
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;
        inputField.setText("");

        try {
            if (text.startsWith("/upload ")) {
                // Redirect to file dialog instead
                appendChat("[SYSTEM] Use the Upload button to send files.\n");
                return;
            }
            if (text.startsWith("/download ")) {
                String fname = text.substring(10).trim();
                sendProtocolCommand("/download " + fname);
                new Thread(() -> downloadFile(fname)).start();
                return;
            }
            dos.writeUTF(Encryption.encrypt(text));
            dos.flush();
            if (text.equals("/exit")) {
                running = false;
                socket.close();
                System.exit(0);
            }
        } catch (IOException e) {
            appendChat("[SYSTEM] Failed to send: " + e.getMessage() + "\n");
        }
    }

    private void sendCommand(String cmd) {
        try {
            if (dos != null) {
                dos.writeUTF(Encryption.encrypt(cmd));
                dos.flush();
            }
        } catch (IOException ignored) {}
    }

    private void sendProtocolCommand(String cmd) throws IOException {
        responseQueue.clear();
        synchronized (protocolLock) {
            pauseReader = true;
        }
        dos.writeUTF(Encryption.encrypt(cmd));
        dos.flush();
    }

    private void resumeProtocolReader() {
        synchronized (protocolLock) {
            pauseReader = false;
            protocolLock.notifyAll();
        }
    }

    private String waitForProtocolResponse() throws InterruptedException {
        return responseQueue.take();
    }

    private void sendFile(File file) {
        if (!file.exists()) { appendChat("[SYSTEM] File not found.\n"); return; }
        if (file.length() > 5 * 1024 * 1024) { appendChat("[SYSTEM] File exceeds 5 MB limit.\n"); return; }
        try {
            sendProtocolCommand("/upload " + file.getName());

            String response;
            try {
                response = waitForProtocolResponse();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                appendChat("[SYSTEM] Upload interrupted.\n");
                resumeProtocolReader();
                return;
            }

            if (!response.equals("UPLOAD_READY")) {
                appendChat("[SERVER] " + response + "\n");
                resumeProtocolReader();
                return;
            }
            resumeProtocolReader();

            dos.writeLong(file.length());
            dos.flush();

            try (FileInputStream fis = new FileInputStream(file)) {
                byte[] buffer = new byte[4096];
                int read;
                while ((read = fis.read(buffer)) != -1) dos.write(buffer, 0, read);
                dos.flush();
            }
            appendChat("[CLIENT] Upload sent. Waiting for server confirmation...\n");
        } catch (IOException e) {
            appendChat("[SYSTEM] Upload failed: " + e.getMessage() + "\n");
        }
    }

    private void downloadFile(String filename) {
        try {
            String header;
            try {
                header = waitForProtocolResponse();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                appendChat("[SYSTEM] Download interrupted.\n");
                resumeProtocolReader();
                return;
            }
            if (header.startsWith("DOWNLOAD_FAIL")) {
                appendChat("[SERVER] " + header.replace("DOWNLOAD_FAIL ", "") + "\n");
                resumeProtocolReader();
                return;
            }
            if (!header.startsWith("DOWNLOAD_READY")) {
                appendChat("[CLIENT] Unexpected: " + header + "\n");
                resumeProtocolReader();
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
            appendChat("[CLIENT] Downloaded: " + dest.getAbsolutePath() + "\n");
        } catch (IOException e) {
            appendChat("[SYSTEM] Download failed: " + e.getMessage() + "\n");
        } finally {
            resumeProtocolReader();
        }
    }

    private void appendChat(String text) {
        SwingUtilities.invokeLater(() -> {
            chatArea.append(text);
            chatArea.setCaretPosition(chatArea.getDocument().getLength());
        });
    }

    private void setWelcomeUser(String user) {
        this.username = user;
        SwingUtilities.invokeLater(() -> {
            if (welcomeLabel != null) {
                welcomeLabel.setText("Welcome back, " + user + "!");
            }
            if (statusLabel != null) {
                statusLabel.setText("Logged in as: " + user + "   ");
                statusLabel.setForeground(new Color(200, 240, 210));
            }
            if (userList != null) {
                userList.repaint();
            }
        });
    }

    private void setStatus(String msg, Color color) {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText(msg + "   ");
            statusLabel.setForeground(color);
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(ClientGUI::new);
    }
}