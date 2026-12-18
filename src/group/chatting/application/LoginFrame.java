package group.chatting.application;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.ConnectException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Start every client from here. Replaces UserOne / UserTwo / UserThree. */
public class LoginFrame extends JFrame {

    static final String HOST = "localhost";
    static final int PORT = 2003;

    private final JTextField userField = new JTextField();
    private final JPasswordField passField = new JPasswordField();
    private final JButton loginBtn = new JButton("Login");
    private final JLabel message = new JLabel(" ");

    public LoginFrame() {
        setTitle("Minor Project - Login");
        setLayout(null);
        getContentPane().setBackground(Color.WHITE);

        JPanel header = new JPanel(null);
        header.setBackground(new Color(7, 94, 84));
        header.setBounds(0, 0, 350, 60);
        JLabel title = new JLabel("Group Chat Login");
        title.setForeground(Color.WHITE);
        title.setFont(new Font("SAN_SERIF", Font.BOLD, 20));
        title.setBounds(20, 15, 250, 30);
        header.add(title);
        add(header);

        JLabel u = new JLabel("Username");
        u.setBounds(30, 85, 100, 20);
        add(u);
        userField.setBounds(30, 108, 290, 30);
        add(userField);

        JLabel p = new JLabel("Password");
        p.setBounds(30, 150, 100, 20);
        add(p);
        passField.setBounds(30, 173, 290, 30);
        add(passField);

        loginBtn.setBounds(30, 220, 290, 38);
        loginBtn.setBackground(new Color(7, 94, 84));
        loginBtn.setForeground(Color.WHITE);
        add(loginBtn);

        message.setForeground(Color.RED);
        message.setBounds(30, 265, 290, 20);
        add(message);

        loginBtn.addActionListener(e -> doLogin());
        passField.addActionListener(e -> doLogin());

        setSize(350, 340);
        setLocationRelativeTo(null);
        setResizable(false);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setVisible(true);
    }

    private void doLogin() {
        final String username = userField.getText().trim();
        final String password = new String(passField.getPassword());
        if (username.isEmpty() || password.isEmpty()) {
            message.setText("Enter username and password");
            return;
        }
        if (username.contains("|")) {
            message.setText("Invalid username");
            return;
        }
        loginBtn.setEnabled(false);
        message.setText("Connecting...");

        new Thread(() -> {
            try {
                Socket socket = new Socket(HOST, PORT);
                socket.setSoTimeout(15000);
                BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

                writer.write("LOGIN|" + username + "|" + password + "\n");
                writer.flush();

                String reply = reader.readLine();
                if (reply != null && reply.startsWith("OK|")) {
                    String[] parts = reply.split("\\|", 3);
                    socket.setSoTimeout(0);
                    SwingUtilities.invokeLater(() -> {
                        new ChatWindow(socket, reader, writer, parts[1], parts[2]);
                        dispose();
                    });
                } else {
                    socket.close();
                    String reason = (reply != null && reply.startsWith("DENIED|")) ? reply.substring(7) : "Login failed";
                    showError(reason);
                }
            } catch (ConnectException e) {
                showError("Cannot connect. Is the server running?");
            } catch (Exception e) {
                showError("Connection error: " + e.getMessage());
            }
        }).start();
    }

    private void showError(String text) {
        SwingUtilities.invokeLater(() -> {
            message.setText(text);
            loginBtn.setEnabled(true);
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(LoginFrame::new);
    }
}