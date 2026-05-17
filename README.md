# Distributed File Sharing and Chat System

A Java-based distributed networking application developed for Computer Networks Lab Assignment 4.  
The system allows multiple clients to connect simultaneously, communicate in real time, and share files through a centralized server.

---

## Features

- Multi-client communication
- Group chat system
- Private messaging
- File upload and download
- Java Swing GUI client
- XOR + Base64 encrypted communication
- Persistent chat history
- Server-side logging
- Online user tracking

---

## Technologies Used

- Java
- Java Swing
- TCP Socket Programming
- Multithreading
- File Handling
- PowerShell Scripts

---

## Project Structure

```text
Assignment4/
├── Server/
│   ├── Server.java
│   ├── ClientHandler.java
│   ├── FileManager.java
│   ├── Logger.java
│   ├── Encryption.java
│   ├── ChatHistory.java
│   └── users.txt
│
├── Client/
│   ├── Client.java
│   └── ClientGUI.java
│
├── SharedFiles/
├── Logs/
│   ├── server_log.txt
│   └── chat_history.txt
│
├── screenshots/
├── build.ps1
├── run.ps1
└── README.md
```

---

## Screenshots

### Login Screen

![Login](Screenshots/login.png)

### Chat Window

![Chat](screenshots/chat.png)

---

## Authentication

Credentials are loaded from:

```text
Server/users.txt
```

Example test users:

```text
Ali 123
Sara abc
Ahmed ****
Faiqa ***
```

---

## Available Commands

| Command | Description |
|---|---|
| Normal text | Send group chat message |
| `/private <user> <msg>` | Send private message |
| `/upload <filepath>` | Upload file to server |
| `/download <filename>` | Download file |
| `/users` | Show online users |
| `/help` | Display commands |
| `/exit` | Disconnect from server |

---

## How to Compile

Run the PowerShell build script from the project root:

```powershell
.\build.ps1
```

All Java source files will be compiled into the `out` directory.

---

## How to Run

### Start Server

```powershell
java -cp out Server.Server
```

### Start Console Client

```powershell
java -cp out app.Client
```

### Start GUI Client

```powershell
.\run.ps1
```

or:

```powershell
java -cp out app.Main
```

---

## Bonus Features

### GUI Client

`ClientGUI.java`

- Swing-based graphical interface
- User list panel
- Upload/download buttons
- Login dialog
- Real-time chat window

### Encryption

`Encryption.java`

All messages and commands are:
- XOR encrypted
- Base64 encoded

before transmission between client and server.

### Persistent Chat History

`ChatHistory.java`

- Public chat messages are stored in:
  
```text
Logs/chat_history.txt
```

- Last 50 messages are replayed when a user reconnects.

---

## Testing

1. Start the server
2. Open multiple client instances
3. Login using different users
4. Test:
   - Group chat
   - Private messaging
   - File upload/download
   - User listing
   - Client disconnects

Check:

```text
Logs/server_log.txt
```

for server activity and audit logs.

---

## Notes

- Maximum upload size: 5 MB
- Multiple clients supported concurrently
- Built for academic and educational purposes