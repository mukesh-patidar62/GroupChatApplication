package group.chatting.application;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Protocol (one text line each):
 *   client -> server : LOGIN|username|password        MSG|text
 *   server -> client : OK|username|fullName           DENIED|reason
 *                      MSG|username|fullName|HH:mm|text   HISTORY_END     ERR|reason
 */
public class Server implements Runnable {

    static final int PORT = 2003;
    static final String GROUP_NAME = "Minor Project";
    static final int HISTORY_SIZE = 50;
    static final int MAX_LENGTH = 1000;

    static DatabaseManager db;
    static int groupId;
    static final List<Server> clients = new CopyOnWriteArrayList<>();

    private final Socket socket;
    private BufferedWriter writer;
    private DatabaseManager.User user;

    public Server(Socket socket) {
        this.socket = socket;
    }

    /** synchronized: history and live broadcasts may write to the same client from different threads. */
    synchronized void send(String line) throws IOException {
        writer.write(line);
        writer.write("\n");
        writer.flush();
    }

    static void broadcast(String line) {
        for (Server c : clients) {
            try {
                c.send(line);
            } catch (IOException e) {
                clients.remove(c);   // that client is gone
            }
        }
    }

    public void run() {
        try {
            socket.setSoTimeout(30000);   // a client must log in within 30 seconds
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

            user = login(reader.readLine());
            if (user == null) {
                send("DENIED|Invalid username or password");
                return;
            }
            socket.setSoTimeout(0);

            send("OK|" + user.username + "|" + user.fullName);
            for (DatabaseManager.ChatMessage m : db.loadHistory(groupId, HISTORY_SIZE)) {
                send("MSG|" + m.username + "|" + m.fullName + "|" + m.time + "|" + m.text);
            }
            send("HISTORY_END");
            clients.add(this);
            System.out.println(user.fullName + " joined");

            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.startsWith("MSG|")) continue;
                String text = line.substring(4).trim();
                if (text.isEmpty()) continue;
                if (text.length() > MAX_LENGTH) text = text.substring(0, MAX_LENGTH);

                try {
                    db.saveMessage(groupId, user.id, text);
                } catch (SQLException e) {
                    e.printStackTrace();
                    send("ERR|Message could not be saved");
                    continue;
                }
                System.out.println("Received " + user.fullName + ": " + text);
                String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
                // the sender name comes from the login session, not from the client
                broadcast("MSG|" + user.username + "|" + user.fullName + "|" + time + "|" + text);
            }
        } catch (Exception e) {
            // client closed the window or the connection broke
        } finally {
            clients.remove(this);
            if (user != null) System.out.println(user.fullName + " left");
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    private DatabaseManager.User login(String line) {
        if (line == null) return null;
        String[] p = line.split("\\|", 3);          // password may itself contain '|'
        if (p.length < 3 || !p[0].equals("LOGIN")) return null;
        try {
            DatabaseManager.User u = db.authenticate(p[1].trim(), p[2]);
            return (u != null && db.isMember(groupId, u.id)) ? u : null;
        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }

    public static void main(String[] args) throws Exception {
        db = new DatabaseManager();
        groupId = db.getGroupId(GROUP_NAME);
        if (groupId == -1) {
            System.out.println("Group not found. Run SetupUsers first.");
            return;
        }
        ServerSocket s = new ServerSocket(PORT);
        System.out.println("Server started on port " + PORT);
        while (true) {
            Socket socket = s.accept();
            new Thread(new Server(socket)).start();
        }
    }
}
