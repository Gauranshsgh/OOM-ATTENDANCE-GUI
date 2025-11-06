import javax.swing.*;
import java.awt.*;

public class StudentDashboard extends JFrame {

    private JTabbedPane tabbedPane;
    private int studentUserId;

    public StudentDashboard(int userId) {
        this.studentUserId = userId; // Store the logged-in student's ID

        setTitle("Student Dashboard");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        tabbedPane = new JTabbedPane();

        // 1. Create and add the "My Profile" tab
        // We pass the student's ID to the panel
        JPanel profilePanel = new ProfilePanel(studentUserId);
        tabbedPane.addTab("My Profile", profilePanel);

        // 2. Create and add the "View Timetable" tab
        JPanel timetablePanel = new TimetablePanel(studentUserId);
        tabbedPane.addTab("View Timetable", timetablePanel);

        // 3. Add placeholders for future tabs
        tabbedPane.addTab("My Attendance", new MyAttendancePanel(studentUserId));
        tabbedPane.addTab("Attendance Graph", new JPanel());
        tabbedPane.addTab("Messages", new StudentMessagingPanel(studentUserId));

        // Add the tabbedPane to the JFrame
        add(tabbedPane, BorderLayout.CENTER);
    }
}