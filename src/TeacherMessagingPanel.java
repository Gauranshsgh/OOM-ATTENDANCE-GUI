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
    
    // GUI Components
    private JComboBox<RecipientItem> recipientComboBox;
    private JTextArea messageTextArea;
    private JButton sendButton;
    private JTable messageTable;
    private DefaultTableModel tableModel;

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
        loadRecipients();
        loadMessages();
        
        sendButton.addActionListener(e -> sendMessage());
    }

    /**
     * Loads all possible recipients into the JComboBox.
     * This includes "All Students", all sections, and all individual students.
     */
    private void loadRecipients() {
        recipientComboBox.removeAllItems();
        
        try (Connection conn = DatabaseConnector.getConnection()) {
            
            // 1. Add "All Students" option
            recipientComboBox.addItem(new RecipientItem(0, "All Students", RecipientType.ALL));

            // 2. Add all Sections
            String sqlSections = "SELECT section_id, section_name FROM sections";
            try (PreparedStatement stmt = conn.prepareStatement(sqlSections);
                 ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    recipientComboBox.addItem(new RecipientItem(
                            rs.getInt("section_id"),
                            "Section: " + rs.getString("section_name"),
                            RecipientType.SECTION
                    ));
                }
            }
            
            // 3. Add all individual Students
            String sqlStudents = "SELECT u.user_id, s.full_name " +
                                 "FROM users u " +
                                 "JOIN students s ON u.user_id = s.user_id " +
                                 "WHERE u.user_type = 'Student' ORDER BY s.full_name";
            try (PreparedStatement stmt = conn.prepareStatement(sqlStudents);
                 ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    recipientComboBox.addItem(new RecipientItem(
                            rs.getInt("user_id"),
                            rs.getString("full_name"),
                            RecipientType.INDIVIDUAL
                    ));
                }
            }
            
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    /**
     * Loads messages sent *to* the teacher.
     */
    private void loadMessages() {
        tableModel.setRowCount(0); // Clear table

        String sql = "SELECT m.message_content, m.timestamp, u_sender.username as sender_name " +
                     "FROM messages m " +
                     "JOIN users u_sender ON m.sender_user_id = u_sender.user_id " +
                     "WHERE m.receiver_user_id = ? " + // Only messages *to* the teacher
                     "ORDER BY m.timestamp DESC";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, teacherUserId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Vector<Object> row = new Vector<>();
                    row.add(rs.getTimestamp("timestamp"));
                    row.add(rs.getString("sender_name"));
                    
                    // Decrypt the message
                    String decryptedMessage = EncryptionUtil.decrypt(rs.getString("message_content"));
                    row.add(decryptedMessage);
                    
                    tableModel.addRow(row);
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    /**
     * Sends a message. This logic is complex as it handles
     * the different recipient types.
     */
    private void sendMessage() {
        RecipientItem recipient = (RecipientItem) recipientComboBox.getSelectedItem();
        String messageContent = messageTextArea.getText();

        if (recipient == null) return;
        if (messageContent.trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Message cannot be empty.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // 1. Encrypt the message ONCE
        String encryptedMessage = EncryptionUtil.encrypt(messageContent);
        if (encryptedMessage == null) {
             JOptionPane.showMessageDialog(this, "Error: Message encryption failed.", "Error", JOptionPane.ERROR_MESSAGE);
             return;
        }

        // 2. Get the list of IDs to send to
        List<Integer> recipientIds = getRecipientUserIds(recipient);
        if (recipientIds.isEmpty()) {
             JOptionPane.showMessageDialog(this, "No recipients found.", "Error", JOptionPane.ERROR_MESSAGE);
             return;
        }
        
        // 3. Insert into DB (using a transaction)
        String sql = "INSERT INTO messages (sender_user_id, receiver_user_id, message_content) VALUES (?, ?, ?)";
        Connection conn = null;
        
        try {
            conn = DatabaseConnector.getConnection();
            conn.setAutoCommit(false); // Start transaction
            
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                for (int receiverId : recipientIds) {
                    stmt.setInt(1, teacherUserId);
                    stmt.setInt(2, receiverId);
                    stmt.setString(3, encryptedMessage);
                    stmt.addBatch(); // Add to batch
                }
                stmt.executeBatch(); // Execute all inserts
            }
            
            conn.commit(); // Commit
            JOptionPane.showMessageDialog(this, "Message sent to " + recipientIds.size() + " recipient(s).");
            messageTextArea.setText(""); // Clear text area
            
        } catch (SQLException ex) {
            try { if (conn != null) conn.rollback(); } catch (SQLException e) { e.printStackTrace(); }
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Database Error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        } finally {
            try { if (conn != null) conn.setAutoCommit(true); conn.close(); } catch (SQLException e) { e.printStackTrace(); }
        }
    }

    /**
     * Helper method to get a list of all target user_ids based
     * on the selected recipient.
     */
    private List<Integer> getRecipientUserIds(RecipientItem recipient) {
        List<Integer> ids = new ArrayList<>();
        String sql;
        
        try (Connection conn = DatabaseConnector.getConnection()) {
            switch (recipient.type) {
                case INDIVIDUAL:
                    ids.add(recipient.id); // Just the one ID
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

    // --- Helper classes for the ComboBox ---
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
            return name; // This is what shows in the dropdown
        }
    }
}