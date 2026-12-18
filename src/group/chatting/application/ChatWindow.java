package group.chatting.application;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.Socket;

/** The chat screen (your UserOne layout) for any logged-in user. */
public class ChatWindow implements ActionListener, Runnable {

    private final Socket socket;
    private final BufferedReader reader;
    private final BufferedWriter writer;
    private final String username;

    private final JFrame f = new JFrame();
    private final Box vertical = Box.createVerticalBox();
    private final JTextField text = new JTextField();
    private final JScrollPane scroll;

    ChatWindow(Socket socket, BufferedReader reader, BufferedWriter writer, String username, String fullName) {
        this.socket = socket;
        this.reader = reader;
        this.writer = writer;
        this.username = username;

        f.setTitle(fullName);
        f.setLayout(null);

        JPanel a1 = new JPanel(new BorderLayout());
        a1.add(vertical, BorderLayout.PAGE_START);
        scroll = new JScrollPane(a1);
        scroll.setBounds(5, 75, 440, 520);
        scroll.setBorder(null);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        f.add(scroll);

        text.setBounds(5, 605, 310, 40);
        text.setFont(new Font("SAN_SERIF", Font.PLAIN, 16));
        f.add(text);

        JButton send = new JButton("Send");
        send.setBounds(320, 605, 123, 40);
        send.setBackground(new Color(7, 94, 84));
        send.setForeground(Color.WHITE);
        send.setFont(new Font("SAN_SERIF", Font.PLAIN, 16));
        send.addActionListener(this);
        text.addActionListener(this);
        f.add(send);

        JPanel p1 = new JPanel(null);
        p1.setBackground(new Color(7, 94, 84));
        p1.setBounds(0, 0, 450, 70);
        f.add(p1);

        JLabel back = new JLabel(loadIcon("3.png", 25, 25));
        back.setBounds(5, 20, 25, 25);
        back.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent ae) { closeAndExit(); }
        });
        p1.add(back);

        JLabel profile = new JLabel(loadIcon("1.jpeg", 50, 50));
        profile.setBounds(40, 10, 50, 50);
        p1.add(profile);

        JLabel video = new JLabel(loadIcon("video.png", 30, 30));
        video.setBounds(290, 20, 30, 30);
        p1.add(video);

        JLabel phone = new JLabel(loadIcon("phone.png", 35, 30));
        phone.setBounds(350, 20, 35, 30);
        p1.add(phone);

        JLabel menu = new JLabel(loadIcon("3icon.png", 10, 25));
        menu.setBounds(410, 20, 10, 25);
        p1.add(menu);

        JLabel groupName = new JLabel("Minor Project");
        groupName.setBounds(110, 15, 150, 18);
        groupName.setForeground(Color.WHITE);
        groupName.setFont(new Font("SAN_SERIF", Font.BOLD, 18));
        p1.add(groupName);

        JLabel status = new JLabel("Govind, Jayant, Mukesh");
        status.setBounds(110, 35, 170, 18);
        status.setForeground(Color.WHITE);
        status.setFont(new Font("SAN_SERIF", Font.BOLD, 14));
        p1.add(status);

        f.setSize(465, 700);
        f.setLocationRelativeTo(null);
        f.getContentPane().setBackground(Color.WHITE);
        f.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        f.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) { closeAndExit(); }
        });
        f.setVisible(true);

        new Thread(this).start();   // background thread that listens for server lines
    }

    private ImageIcon loadIcon(String file, int w, int h) {
        java.net.URL url = ClassLoader.getSystemResource("icons/" + file);
        if (url == null) return new ImageIcon();     // missing icon: show nothing instead of crashing
        Image scaled = new ImageIcon(url).getImage().getScaledInstance(w, h, Image.SCALE_DEFAULT);
        return new ImageIcon(scaled);
    }

    private void closeAndExit() {
        try { socket.close(); } catch (IOException ignored) {}
        System.exit(0);
    }

    /** Send button / Enter key. The message is shown when the server echoes it back (so what you see is what was stored). */
    public void actionPerformed(ActionEvent ae) {
        String msg = text.getText().trim();
        if (msg.isEmpty()) return;
        try {
            writer.write("MSG|" + msg + "\n");
            writer.flush();
            text.setText("");
        } catch (IOException e) {
            JOptionPane.showMessageDialog(f, "Connection lost");
            closeAndExit();
        }
    }

    /** Listener thread: reads server lines and updates the screen on the Swing thread. */
    public void run() {
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("MSG|")) {
                    String[] p = line.split("\\|", 5);     // MSG|username|fullName|time|text
                    if (p.length == 5) {
                        final String[] m = p;
                        SwingUtilities.invokeLater(() -> addMessage(m[1], m[2], m[3], m[4]));
                    }
                } else if (line.startsWith("ERR|")) {
                    final String err = line.substring(4);
                    SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(f, err));
                }
            }
        } catch (Exception e) {
            // socket closed
        }
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(f, "Disconnected from server");
            System.exit(0);
        });
    }

    private void addMessage(String senderUsername, String senderName, String time, String msg) {
        boolean mine = senderUsername.equals(username);
        JPanel bubble = formatLabel(mine ? null : senderName, msg, time);
        JPanel row = new JPanel(new BorderLayout());
        row.add(bubble, mine ? BorderLayout.LINE_END : BorderLayout.LINE_START);
        vertical.add(row);
        vertical.add(Box.createVerticalStrut(15));
        f.validate();
        SwingUtilities.invokeLater(() -> {
            JScrollBar bar = scroll.getVerticalScrollBar();
            bar.setValue(bar.getMaximum());
        });
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    static JPanel formatLabel(String sender, String msg, String time) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        String html = (sender == null ? "" : "<b>" + escape(sender) + "</b><br>") + escape(msg);
        JLabel output = new JLabel("<html><p style=\"width: 150px\">" + html + "</p></html>");
        output.setFont(new Font("Tahoma", Font.PLAIN, 16));
        output.setBackground(new Color(37, 211, 102));
        output.setOpaque(true);
        output.setBorder(new EmptyBorder(15, 15, 15, 50));
        panel.add(output);

        panel.add(new JLabel(time));
        return panel;
    }
}