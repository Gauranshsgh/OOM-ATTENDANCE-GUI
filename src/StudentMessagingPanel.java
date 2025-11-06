import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Vector;

public class StudentMessagingPanel extends JPanel {

    private int studentUserId;
    
    // GUI Components
    private JComboBox<TeacherItem> teacherComboBox;
    private JTextArea messageTextArea;
    private JButton sendButton;
    private JTable messageTable;
    private DefaultTableModel tableModel;

    public StudentMessagingPanel(int userId) {
        this.studentUserId = userId;
        setLayout(new BorderLayout(10, 10));

        // --- 1. Top Panel (Send Message) ---
        JPanel sendPanel = new JPanel(new BorderLayout(5, 5));
        sendPanel.setBorder(BorderFactory.createTitledBorder("Send New Message"));

        JPanel formPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        formPanel.add(new JLabel("To Teacher:"));
        teacherComboBox = new JComboBox<>();
        formPanel.add(teacherComboBox);
        
        sendPanel.add(formPanel, BorderLayout.NORTH);

        messageTextArea = new JTextArea(5, 40);
        JScrollPane textScrollPane = new JScrollPane(messageTextArea);
        sendPanel.add(textScrollPane, BorderLayout.CENTER);

        sendButton = new JButton("Send Message");
        sendPanel.add(sendButton, BorderLayout.SOUTH);

        add(sendPanel, BorderLayout.NORTH);

        // --- 2. Center Panel (Message History) ---
        String[] columnNames = {"Date", "From/To", "Message"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        messageTable = new JTable(tableModel);
        
        JScrollPane tableScrollPane = new JScrollPane(messageTable);
        tableScrollPane.setBorder(BorderFactory.createTitledBorder("Message History"));
        add(tableScrollPane, BorderLayout.CENTER);

        // --- 3. Load data and add listeners ---
        loadTeachers();
        loadMessages();
        
        sendButton.addActionListener(e -> sendMessage());
        
        // Add listener to mark messages as read when a row is clicked
        messageTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                markMessageAsRead();
            }
        });
    }

    private void loadTeachers() {
        String sql = "SELECT user_id, username FROM users WHERE user_type = 'Teacher'";
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            
            teacherComboBox.removeAllItems();
            while (rs.next()) {
                teacherComboBox.addItem(new TeacherItem(
                        rs.getInt("user_id"),
                        rs.getString("username")
                ));
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void loadMessages() {
        tableModel.setRowCount(0); // Clear table

        // This query gets all messages sent TO or FROM the student
        String sql = "SELECT m.message_content, m.timestamp, m.sender_user_id, " +
                     "u_sender.username as sender_name, u_receiver.username as receiver_name " +
                     "FROM messages m " +
                     "JOIN users u_sender ON m.sender_user_id = u_sender.user_id " +
                     "JOIN users u_receiver ON m.receiver_user_id = u_receiver.user_id " +
                     "WHERE m.sender_user_id = ? OR m.receiver_user_id = ? " +
                     "ORDER BY m.timestamp DESC";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, studentUserId);
            stmt.setInt(2, studentUserId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Vector<Object> row = new Vector<>();
                    row.add(rs.getTimestamp("timestamp"));
                    
                    // Decrypt the message
                    String decryptedMessage = EncryptionUtil.decrypt(rs.getString("message_content"));
                    
                    // Figure out who the "other person" is
                    int senderId = rs.getInt("sender_user_id");
                    if (senderId == studentUserId) {
                        row.add("To: " + rs.getString("receiver_name"));
                    } else {
                        row.add("From: " + rs.getString("sender_name"));
                    }
                    
                    row.add(decryptedMessage);
                    tableModel.addRow(row);
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void sendMessage() {
        TeacherItem selectedTeacher = (TeacherItem) teacherComboBox.getSelectedItem();
        String messageContent = messageTextArea.getText();

        if (selectedTeacher == null) {
            JOptionPane.showMessageDialog(this, "Please select a teacher.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (messageContent.trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Message cannot be empty.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // Encrypt the message before sending
        String encryptedMessage = EncryptionUtil.encrypt(messageContent);
        if (encryptedMessage == null) {
             JOptionPane.showMessageDialog(this, "Error: Message encryption failed.", "Error", JOptionPane.ERROR_MESSAGE);
             return;
        }

        String sql = "INSERT INTO messages (sender_user_id, receiver_user_id, message_content) VALUES (?, ?, ?)";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, studentUserId);
            stmt.setInt(2, selectedTeacher.id);
            stmt.setString(3, encryptedMessage);
            
            int rowsAffected = stmt.executeUpdate();
            if (rowsAffected > 0) {
                JOptionPane.showMessageDialog(this, "Message Sent!");
                messageTextArea.setText(""); // Clear text area
                loadMessages(); // Refresh message history
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
             JOptionPane.showMessageDialog(this, "Database Error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
    
    private void markMessageAsRead() {
        // This is a simple version. A real app would get the message ID
        // from the table and update the 'is_read' flag in the DB.
        // For now, this just shows where the logic would go.
    }

    /**
     * Helper class to store Teacher ID and Name in the JComboBox.
     */
    private static class TeacherItem {
        int id;
        String name;

        TeacherItem(int id, String name) {
            this.id = id;
            this.name = name;
        }

        @Override
        public String toString() {
            return name; // This is what shows in the dropdown
        }
    }
}