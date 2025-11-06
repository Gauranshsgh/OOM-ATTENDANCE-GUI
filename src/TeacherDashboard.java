import javax.swing.*;
import java.awt.*;

public class TeacherDashboard extends JFrame {

    // The JTabbedPane will hold all our different feature panels
    private JTabbedPane tabbedPane;
    private int teacherUserId; // We'll use this later for messaging

    public TeacherDashboard(int userId) {
        this.teacherUserId = userId; // Store the ID
        
        setTitle("Teacher Dashboard");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null); // Center

        // Initialize the JTabbedPane
        tabbedPane = new JTabbedPane();

        // 1. Create and add the Student Management tab
        // We create a new, separate class for this panel to keep our code organized
        JPanel studentPanel = new StudentManagementPanel();
        tabbedPane.addTab("Student Management", studentPanel);

        // 2. Add placeholder tabs for future features
        tabbedPane.addTab("Mark Attendance", new AttendancePanel());
        tabbedPane.addTab("Attendance Reports", new JPanel()); // Empty placeholder

        // We pass the teacher's user ID, which we stored in the constructor
        tabbedPane.addTab("Messaging", new TeacherMessagingPanel(this.teacherUserId));
        tabbedPane.addTab("Upload Timetable", new TimetableManagementPanel());
        
        // Add the tabbedPane to the JFrame
        // Use BorderLayout to make it fill the whole window
        add(tabbedPane, BorderLayout.CENTER);
    }
}