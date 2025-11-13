import javax.swing.*;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import java.awt.*;
import java.awt.event.ActionEvent; 
import java.awt.event.ActionListener;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class TeacherDashboard extends JFrame {

    private JTabbedPane tabbedPane;
    private int teacherUserId;

    private javax.swing.Timer notificationTimer;
    private int messageTabIndex = -1;
    
    // --- NEW: References to panels ---
    private TeacherMessagingPanel messagingPanel;
    private LeaveManagementPanel leaveManagementPanel;
    // ---

    public TeacherDashboard(int userId) {
        this.teacherUserId = userId;
        
        setTitle("Teacher Dashboard");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout()); 

        tabbedPane = new JTabbedPane();

        // --- UPDATED: Store references to panels ---
        tabbedPane.addTab("Student Management", new StudentManagementPanel());
        tabbedPane.addTab("Mark Attendance", new AttendancePanel());
        
        // We left this one commented out from before
        // tabbedPane.addTab("Attendance Reports", new ReportExportPanel()); 
        
        messagingPanel = new TeacherMessagingPanel(this.teacherUserId);
        tabbedPane.addTab("Messaging", messagingPanel);
        messageTabIndex = tabbedPane.indexOfComponent(messagingPanel);
        
        tabbedPane.addTab("Upload Timetable", new TimetableManagementPanel());
        
        leaveManagementPanel = new LeaveManagementPanel();
        tabbedPane.addTab("Leave Requests", leaveManagementPanel);
        // ---

        add(tabbedPane, BorderLayout.CENTER);

        // --- Logout Button ---
        JPanel southPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT)); 
        JButton logoutButton = new JButton("Logout");
        southPanel.add(logoutButton);
        logoutButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (notificationTimer != null) {
                    notificationTimer.stop();
                }
                dispose(); 
                SwingUtilities.invokeLater(() -> new LoginScreen().setVisible(true));
            }
        });
        add(southPanel, BorderLayout.SOUTH);
        // ---

        startNotificationTimer();
        addTabChangeListener(); // This method is now much more important
    }

    // --- (startNotificationTimer, checkUnreadMessages, updateMessageTabTitle are unchanged) ---
    private void startNotificationTimer() {
        notificationTimer = new javax.swing.Timer(10000, e -> checkUnreadMessages());
        notificationTimer.setInitialDelay(0); 
        notificationTimer.start();
    }

    private void checkUnreadMessages() {
        SwingWorker<Integer, Void> worker = new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                // ... (database logic is the same)
                String sql = "SELECT COUNT(*) FROM messages WHERE receiver_user_id = ? AND is_read = FALSE";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, teacherUserId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            return rs.getInt(1);
                        }
                    }
                } catch (SQLException ex) {
                    ex.printStackTrace();
                    notificationTimer.stop();
                }
                return 0;
            }
            @Override
            protected void done() {
                try {
                    int unreadCount = get();
                    updateMessageTabTitle(unreadCount); 
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        };
        worker.execute();
    }

    private void updateMessageTabTitle(int count) {
        if (messageTabIndex == -1) return;
        SwingUtilities.invokeLater(() -> {
            if (count > 0) {
                tabbedPane.setTitleAt(messageTabIndex, "Messaging (" + count + ") 🔔");
            } else {
                tabbedPane.setTitleAt(messageTabIndex, "Messaging");
            }
        });
    }
    
    // --- UPDATED: addTabChangeListener ---
    private void addTabChangeListener() {
        tabbedPane.addChangeListener(new ChangeListener() {
            @Override
            public void stateChanged(ChangeEvent e) {
                // Get the component (the panel) that was just selected
                Component selectedComponent = tabbedPane.getSelectedComponent();

                if (selectedComponent == messagingPanel) {
                    // --- Message Tab Logic ---
                    String currentTitle = tabbedPane.getTitleAt(messageTabIndex);
                    if (currentTitle.contains("🔔")) {
                        markMessagesAsRead();
                    }
                } else if (selectedComponent == leaveManagementPanel) {
                    // --- Leave Tab Logic ---
                    leaveManagementPanel.loadPendingRequests();
                }
            }
        });
    }
    
    // --- (markMessagesAsRead is unchanged) ---
    private void markMessagesAsRead() {
        updateMessageTabTitle(0);
        SwingWorker<Void, Void> worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                // ... (database logic is the same)
                String sql = "UPDATE messages SET is_read = TRUE WHERE receiver_user_id = ? AND is_read = FALSE";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, teacherUserId);
                    stmt.executeUpdate();
                } catch (SQLException ex) {
                    ex.printStackTrace();
                }
                return null;
            }
            @Override
            protected void done() {
                if (messagingPanel != null) {
                    messagingPanel.loadMessages();
                }
            }
        };
        worker.execute();
    }
}