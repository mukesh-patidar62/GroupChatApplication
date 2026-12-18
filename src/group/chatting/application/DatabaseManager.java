package group.chatting.application;

import java.io.FileInputStream;
import java.io.InputStream;
import java.sql.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/** Module M5. The only class that talks to MySQL. Methods are synchronized because many server threads share it. */
public class DatabaseManager {

    public static class User {
        public final int id;
        public final String username;
        public final String fullName;
        public User(int id, String username, String fullName) {
            this.id = id; this.username = username; this.fullName = fullName;
        }
    }

    public static class ChatMessage {
        public final String username, fullName, time, text;
        public ChatMessage(String username, String fullName, String time, String text) {
            this.username = username; this.fullName = fullName; this.time = time; this.text = text;
        }
    }

    private final String url, dbUser, dbPass;
    private Connection con;

    public DatabaseManager() throws Exception {
        Properties p = new Properties();
        try (InputStream in = new FileInputStream("db.properties")) {
            p.load(in);
        }
        url = p.getProperty("db.url");
        dbUser = p.getProperty("db.user");
        dbPass = p.getProperty("db.password");
        con = DriverManager.getConnection(url, dbUser, dbPass);
    }

    /** Re-opens the connection if MySQL closed it after a long idle time. */
    private Connection conn() throws SQLException {
        if (con == null || !con.isValid(2)) {
            con = DriverManager.getConnection(url, dbUser, dbPass);
        }
        return con;
    }

    /** Returns the user if username and password are correct, otherwise null. */
    public synchronized User authenticate(String username, String password) throws SQLException {
        String sql = "SELECT user_id, username, full_name, password_hash FROM users WHERE username = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && PasswordUtil.verify(password, rs.getString("password_hash"))) {
                    return new User(rs.getInt("user_id"), rs.getString("username"), rs.getString("full_name"));
                }
            }
        }
        return null;
    }

    public synchronized boolean isMember(int groupId, int userId) throws SQLException {
        String sql = "SELECT user_id FROM group_members WHERE group_id = ? AND user_id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, groupId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public synchronized int getGroupId(String groupName) throws SQLException {
        try (PreparedStatement ps = conn().prepareStatement("SELECT group_id FROM chat_groups WHERE group_name = ?")) {
            ps.setString(1, groupName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    public synchronized void saveMessage(int groupId, int senderId, String text) throws SQLException {
        String sql = "INSERT INTO messages (group_id, sender_id, message_text) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, groupId);
            ps.setInt(2, senderId);
            ps.setString(3, text);
            ps.executeUpdate();
        }
    }

    /** Last 'limit' messages, oldest first (ready to display). */
    public synchronized List<ChatMessage> loadHistory(int groupId, int limit) throws SQLException {
        String sql = "SELECT u.username, u.full_name, m.message_text, m.sent_at FROM messages m "
                + "JOIN users u ON u.user_id = m.sender_id WHERE m.group_id = ? "
                + "ORDER BY m.message_id DESC LIMIT ?";
        List<ChatMessage> list = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("HH:mm");
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, groupId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new ChatMessage(rs.getString(1), rs.getString(2),
                            rs.getTimestamp(4).toLocalDateTime().format(fmt), rs.getString(3)));
                }
            }
        }
        Collections.reverse(list);   // query returned newest first
        return list;
    }

    // ---------- used only by SetupUsers ----------

    public synchronized int getUserId(String username) throws SQLException {
        try (PreparedStatement ps = conn().prepareStatement("SELECT user_id FROM users WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    public synchronized int createUser(String username, String fullName, String password) throws SQLException {
        int existing = getUserId(username);
        if (existing != -1) return existing;
        String sql = "INSERT INTO users (username, full_name, password_hash) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, fullName);
            ps.setString(3, PasswordUtil.hash(password));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public synchronized int createGroup(String groupName, int createdBy) throws SQLException {
        int existing = getGroupId(groupName);
        if (existing != -1) return existing;
        String sql = "INSERT INTO chat_groups (group_name, created_by) VALUES (?, ?)";
        try (PreparedStatement ps = conn().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, groupName);
            ps.setInt(2, createdBy);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    public synchronized void addMember(int groupId, int userId) throws SQLException {
        if (isMember(groupId, userId)) return;
        try (PreparedStatement ps = conn().prepareStatement("INSERT INTO group_members (group_id, user_id) VALUES (?, ?)")) {
            ps.setInt(1, groupId);
            ps.setInt(2, userId);
            ps.executeUpdate();
        }
    }
}