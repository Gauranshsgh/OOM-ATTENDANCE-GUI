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

public class StudentDashboard extends JFrame {

    private JTabbedPane tabbedPane;
    private int studentUserId;

    private javax.swing.Timer notificationTimer;
    private int messageTabIndex = -1;
    
    // --- NEW: References to panels ---
    private StudentMessagingPanel messagingPanel; 
    private TimetablePanel timetablePanel;
    private MyAttendancePanel myAttendancePanel;
    private StudentLeavePanel studentLeavePanel;
    // ---

    public StudentDashboard(int userId) {
        this.studentUserId = userId; 
        setTitle("Student Dashboard");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout()); 

        tabbedPane = new JTabbedPane();

        // --- UPDATED: Store references to panels ---
        tabbedPane.addTab("My Profile", new ProfilePanel(studentUserId));
        
        timetablePanel = new TimetablePanel(studentUserId);
        tabbedPane.addTab("View Timetable", timetablePanel);
        
        myAttendancePanel = new MyAttendancePanel(studentUserId);
        tabbedPane.addTab("My Attendance", myAttendancePanel);
        
        tabbedPane.addTab("Attendance Graph", new StudentGraphPanel(studentUserId));
        
        messagingPanel = new StudentMessagingPanel(studentUserId);
        tabbedPane.addTab("Messages", messagingPanel);
        messageTabIndex = tabbedPane.indexOfComponent(messagingPanel); 
        
        studentLeavePanel = new StudentLeavePanel(studentUserId);
        tabbedPane.addTab("Apply for Leave", studentLeavePanel);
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
                    stmt.setInt(1, studentUserId);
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
                tabbedPane.setTitleAt(messageTabIndex, "Messages (" + count + ") 🔔");
            } else {
                tabbedPane.setTitleAt(messageTabIndex, "Messages");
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
                } else if (selectedComponent == timetablePanel) {
                    // --- Timetable Tab Logic ---
                    timetablePanel.loadTimetable();
                } else if (selectedComponent == myAttendancePanel) {
                    // --- My Attendance Tab Logic ---
                    myAttendancePanel.loadAttendanceData();
                } else if (selectedComponent == studentLeavePanel) {
                    // --- Leave Tab Logic ---
                    studentLeavePanel.fetchStudentId(); // This re-loads the status table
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
                    stmt.setInt(1, studentUserId);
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