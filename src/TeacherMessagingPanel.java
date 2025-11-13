import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

public class TeacherMessagingPanel extends JPanel {

    private int teacherUserId;
    
    private JComboBox<RecipientItem> recipientComboBox;
    private JTextArea messageTextArea;
    private JButton sendButton;
    private JTable messageTable;
    private DefaultTableModel tableModel;

    // Helper classes for the ComboBox
    private enum RecipientType { ALL, SECTION, INDIVIDUAL }
    
    private static class RecipientItem {
        int id;
        String name;
        RecipientType type;

        RecipientItem(int id, String name, RecipientType type) {
            this.id = id;
            this.name = name;
            this.type = type;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    public TeacherMessagingPanel(int userId) {
        this.teacherUserId = userId;
        setLayout(new BorderLayout(10, 10));

        // --- 1. Top Panel (Send Message) ---
        JPanel sendPanel = new JPanel(new BorderLayout(5, 5));
        sendPanel.setBorder(BorderFactory.createTitledBorder("Send New Message"));
        JPanel formPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        formPanel.add(new JLabel("To:"));
        recipientComboBox = new JComboBox<>();
        formPanel.add(recipientComboBox);
        sendPanel.add(formPanel, BorderLayout.NORTH);
        messageTextArea = new JTextArea(5, 40);
        JScrollPane textScrollPane = new JScrollPane(messageTextArea);
        sendPanel.add(textScrollPane, BorderLayout.CENTER);
        sendButton = new JButton("Send Message");
        sendPanel.add(sendButton, BorderLayout.SOUTH);
        add(sendPanel, BorderLayout.NORTH);

        // --- 2. Center Panel (Message History) ---
        String[] columnNames = {"Date", "From", "Message"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        messageTable = new JTable(tableModel);
        JScrollPane tableScrollPane = new JScrollPane(messageTable);
        tableScrollPane.setBorder(BorderFactory.createTitledBorder("Incoming Messages"));
        add(tableScrollPane, BorderLayout.CENTER);

        // --- 3. Load data and add listeners ---
        loadRecipients(); // Now a SwingWorker
        loadMessages(); // Now a SwingWorker
        sendButton.addActionListener(e -> sendMessage()); // Now a SwingWorker
    }

    // --- REFACTORED loadRecipients ---
    private void loadRecipients() {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        SwingWorker<Vector<RecipientItem>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<RecipientItem> doInBackground() throws Exception {
                Vector<RecipientItem> items = new Vector<>();
                try (Connection conn = DatabaseConnector.getConnection()) {
                    
                    items.add(new RecipientItem(0, "All Students", RecipientType.ALL));

                    String sqlSections = "SELECT section_id, section_name FROM sections";
                    try (PreparedStatement stmt = conn.prepareStatement(sqlSections);
                         ResultSet rs = stmt.executeQuery()) {
                        while (rs.next()) {
                            items.add(new RecipientItem(
                                    rs.getInt("section_id"),
                                    "Section: " + rs.getString("section_name"),
                                    RecipientType.SECTION
                            ));
                        }
                    }
                    
                    String sqlStudents = "SELECT u.user_id, s.full_name " +
                                         "FROM users u " +
                                         "JOIN students s ON u.user_id = s.user_id " +
                                         "WHERE u.user_type = 'Student' ORDER BY s.full_name";
                    try (PreparedStatement stmt = conn.prepareStatement(sqlStudents);
                         ResultSet rs = stmt.executeQuery()) {
                        while (rs.next()) {
                            items.add(new RecipientItem(
                                    rs.getInt("user_id"),
                                    rs.getString("full_name"),
                                    RecipientType.INDIVIDUAL
                            ));
                        }
                    }
                }
                return items;
            }

            @Override
            protected void done() {
                try {
                    recipientComboBox.removeAllItems();
                    Vector<RecipientItem> items = get();
                    for (RecipientItem item : items) {
                        recipientComboBox.addItem(item);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                } finally {
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        };
        worker.execute();
    }

    // --- REFACTORED loadMessages (NOW PUBLIC) ---
    public void loadMessages() {
        tableModel.setRowCount(0);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        SwingWorker<Vector<Vector<Object>>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<Vector<Object>> doInBackground() throws Exception {
                Vector<Vector<Object>> rows = new Vector<>();
                String sql = "SELECT m.message_content, m.timestamp, u_sender.username as sender_name " +
                             "FROM messages m " +
                             "JOIN users u_sender ON m.sender_user_id = u_sender.user_id " +
                             "WHERE m.receiver_user_id = ? " +
                             "ORDER BY m.timestamp DESC";
                
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, teacherUserId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        while (rs.next()) {
                            Vector<Object> row = new Vector<>();
                            row.add(rs.getTimestamp("timestamp"));
                            row.add(rs.getString("sender_name"));
                            String decryptedMessage = EncryptionUtil.decrypt(rs.getString("message_content"));
                            row.add(decryptedMessage);
                            rows.add(row);
                        }
                    }
                }
                return rows;
            }

            @Override
            protected void done() {
                try {
                    Vector<Vector<Object>> rows = get();
                    for (Vector<Object> row : rows) {
                        tableModel.addRow(row);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                } finally {
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        };
        worker.execute();
    }

    // --- REFACTORED sendMessage ---
    private void sendMessage() {
        RecipientItem recipient = (RecipientItem) recipientComboBox.getSelectedItem();
        String messageContent = messageTextArea.getText();

        if (recipient == null) return;
        if (messageContent.trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Message cannot be empty.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        String encryptedMessage = EncryptionUtil.encrypt(messageContent);
        if (encryptedMessage == null) {
             JOptionPane.showMessageDialog(this, "Error: Message encryption failed.", "Error", JOptionPane.ERROR_MESSAGE);
             return;
        }

        sendButton.setEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        SwingWorker<Integer, Void> worker = new SwingWorker<>() {
            private String errorMessage = null;

            @Override
            protected Integer doInBackground() throws Exception {
                List<Integer> recipientIds = getRecipientUserIds(recipient);
                if (recipientIds.isEmpty()) {
                    errorMessage = "No recipients found.";
                    return 0;
                }
                
                String sql = "INSERT INTO messages (sender_user_id, receiver_user_id, message_content) VALUES (?, ?, ?)";
                Connection conn = null;
                try {
                    conn = DatabaseConnector.getConnection();
                    conn.setAutoCommit(false);
                    try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                        for (int receiverId : recipientIds) {
                            stmt.setInt(1, teacherUserId);
                            stmt.setInt(2, receiverId);
                            stmt.setString(3, encryptedMessage);
                            stmt.addBatch();
                        }
                        stmt.executeBatch();
                    }
                    conn.commit();
                    return recipientIds.size();
                } catch (SQLException ex) {
                    try { if (conn != null) conn.rollback(); } catch (SQLException e) { e.printStackTrace(); }
                    errorMessage = "Database Error: " + ex.getMessage();
                    ex.printStackTrace();
                    return 0;
                } finally {
                    try { if (conn != null) { conn.setAutoCommit(true); conn.close(); } } catch (SQLException e) { e.printStackTrace(); }
                }
            }

            @Override
            protected void done() {
                try {
                    int recipientsCount = get();
                    if (recipientsCount > 0) {
                        JOptionPane.showMessageDialog(TeacherMessagingPanel.this, "Message sent to " + recipientsCount + " recipient(s).");
                        messageTextArea.setText("");
                    } else {
                        JOptionPane.showMessageDialog(TeacherMessagingPanel.this, errorMessage, "Error", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                } finally {
                    sendButton.setEnabled(true);
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        };
        worker.execute();
    }

    private List<Integer> getRecipientUserIds(RecipientItem recipient) {
        // This helper method is called from *within* the SwingWorker,
        // so it's already on a background thread.
        List<Integer> ids = new ArrayList<>();
        String sql;
        
        try (Connection conn = DatabaseConnector.getConnection()) {
            switch (recipient.type) {
                case INDIVIDUAL:
                    ids.add(recipient.id);
                    break;
                case SECTION:
                    sql = "SELECT user_id FROM students WHERE section_id = ?";
                    try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                        stmt.setInt(1, recipient.id);
                        try (ResultSet rs = stmt.executeQuery()) {
                            while (rs.next()) ids.add(rs.getInt("user_id"));
                        }
                    }
                    break;
                case ALL:
                    sql = "SELECT user_id FROM users WHERE user_type = 'Student'";
                    try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                        try (ResultSet rs = stmt.executeQuery()) {
                            while (rs.next()) ids.add(rs.getInt("user_id"));
                        }
                    }
                    break;
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
        return ids;
    }
}