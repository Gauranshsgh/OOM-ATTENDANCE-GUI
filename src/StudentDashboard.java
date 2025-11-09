import javax.swing.*;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import java.awt.*;
import java.awt.event.ActionEvent; // <-- IMPORT THIS
import java.awt.event.ActionListener; // <-- IMPORT THIS
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class StudentDashboard extends JFrame {

    private JTabbedPane tabbedPane;
    private int studentUserId;

    private javax.swing.Timer notificationTimer;
    private int messageTabIndex = -1;
    private StudentMessagingPanel messagingPanel; 

    public StudentDashboard(int userId) {
        this.studentUserId = userId; 

        setTitle("Student Dashboard");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        // --- SET LAYOUT TO BORDERLAYOUT ---
        setLayout(new BorderLayout()); 

        tabbedPane = new JTabbedPane();

        // ... (all your tabbedPane.addTab(...) calls are here)
        tabbedPane.addTab("My Profile", new ProfilePanel(studentUserId));
        tabbedPane.addTab("View Timetable", new TimetablePanel(studentUserId));
        tabbedPane.addTab("My Attendance", new MyAttendancePanel(studentUserId));
        tabbedPane.addTab("Attendance Graph", new StudentGraphPanel(studentUserId));
        messagingPanel = new StudentMessagingPanel(studentUserId);
        tabbedPane.addTab("Messages", messagingPanel);
        messageTabIndex = tabbedPane.indexOfComponent(messagingPanel);
        tabbedPane.addTab("Apply for Leave", new StudentLeavePanel(studentUserId));

        // Add the tabbedPane to the CENTER
        add(tabbedPane, BorderLayout.CENTER);
        
        // --- NEW LOGOUT BUTTON SECTION ---
        JPanel southPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT)); // Align button to the right
        JButton logoutButton = new JButton("Logout");
        southPanel.add(logoutButton);

        logoutButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                // Stop the notification timer
                if (notificationTimer != null) {
                    notificationTimer.stop();
                }
                
                // Close this StudentDashboard window
                dispose(); 
                
                // Open a new LoginScreen
                SwingUtilities.invokeLater(() -> new LoginScreen().setVisible(true));
            }
        });

        // Add the new panel to the BOTTOM
        add(southPanel, BorderLayout.SOUTH);
        // --- END OF NEW SECTION ---
        
        // Start notification system
        startNotificationTimer();
        addTabChangeListener();
    }

    // ... (rest of your notification methods are here) ...

    private void startNotificationTimer() {
        notificationTimer = new javax.swing.Timer(10000, e -> checkUnreadMessages());
        notificationTimer.setInitialDelay(0); 
        notificationTimer.start();
    }

    private void checkUnreadMessages() {
        String sql = "SELECT COUNT(*) FROM messages WHERE receiver_user_id = ? AND is_read = FALSE";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, studentUserId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    int unreadCount = rs.getInt(1);
                    updateMessageTabTitle(unreadCount);
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            notificationTimer.stop();
        }
    }

    private void updateMessageTabTitle(int count) {
        if (messageTabIndex == -1) return; 

        SwingUtilities.invokeLater(() -> {
            if (count > 0) {
                tabbedPane.setTitleAt(messageTabIndex, "Messages (" + count + ") 🔔");
            } else {
                tabbedPane.setTitleAt(messageTabIndex, "Messages");
            }
        });
    }
    
    private void addTabChangeListener() {
        tabbedPane.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                if (tabbedPane.getSelectedIndex() == messageTabIndex) {
                    String currentTitle = tabbedPane.getTitleAt(messageTabIndex);
                    if (currentTitle.contains("🔔")) {
                        markMessagesAsRead();
                    }
                }
            }
        });
    }
    
    private void markMessagesAsRead() {
        String sql = "UPDATE messages SET is_read = TRUE WHERE receiver_user_id = ? AND is_read = FALSE";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, studentUserId);
            stmt.executeUpdate();
            
            updateMessageTabTitle(0);
            
            if (messagingPanel != null) {
                messagingPanel.loadMessages();
            }
            
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }
}