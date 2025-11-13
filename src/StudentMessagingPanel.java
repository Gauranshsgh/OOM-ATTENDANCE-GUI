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
        loadTeachers(); // Now a SwingWorker
        loadMessages(); // Now a SwingWorker
        
        sendButton.addActionListener(e -> sendMessage()); // Now a SwingWorker
    }

    // --- REFACTORED loadTeachers ---
    private void loadTeachers() {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        SwingWorker<Vector<TeacherItem>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<TeacherItem> doInBackground() throws Exception {
                Vector<TeacherItem> teachers = new Vector<>();
                String sql = "SELECT user_id, username FROM users WHERE user_type = 'Teacher'";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql);
                     ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        teachers.add(new TeacherItem(
                                rs.getInt("user_id"),
                                rs.getString("username")
                        ));
                    }
                }
                return teachers;
            }

            @Override
            protected void done() {
                try {
                    teacherComboBox.removeAllItems();
                    Vector<TeacherItem> teachers = get();
                    for (TeacherItem item : teachers) {
                        teacherComboBox.addItem(item);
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
        tableModel.setRowCount(0); // Clear table
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        SwingWorker<Vector<Vector<Object>>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<Vector<Object>> doInBackground() throws Exception {
                Vector<Vector<Object>> rows = new Vector<>();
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
                            String decryptedMessage = EncryptionUtil.decrypt(rs.getString("message_content"));
                            int senderId = rs.getInt("sender_user_id");
                            if (senderId == studentUserId) {
                                row.add("To: " + rs.getString("receiver_name"));
                            } else {
                                row.add("From: " + rs.getString("sender_name"));
                            }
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
        
        sendButton.setEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        SwingWorker<Boolean, Void> worker = new SwingWorker<>() {
            private String errorMessage = null;

            @Override
            protected Boolean doInBackground() throws Exception {
                String sql = "INSERT INTO messages (sender_user_id, receiver_user_id, message_content) VALUES (?, ?, ?)";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    
                    stmt.setInt(1, studentUserId);
                    stmt.setInt(2, selectedTeacher.id);
                    stmt.setString(3, encryptedMessage);
                    
                    int rowsAffected = stmt.executeUpdate();
                    return rowsAffected > 0;
                } catch (SQLException ex) {
                    errorMessage = "Database Error: " + ex.getMessage();
                    ex.printStackTrace();
                    return false;
                }
            }

            @Override
            protected void done() {
                try {
                    boolean success = get();
                    if (success) {
                        JOptionPane.showMessageDialog(StudentMessagingPanel.this, "Message Sent!");
                        messageTextArea.setText("");
                        loadMessages(); // Refresh message history
                    } else {
                        JOptionPane.showMessageDialog(StudentMessagingPanel.this, errorMessage, "Error", JOptionPane.ERROR_MESSAGE);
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
            return name; 
        }
    }
}