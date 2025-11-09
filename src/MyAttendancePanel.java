import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Vector;

public class MyAttendancePanel extends JPanel {

    private int studentUserId;
    private JTable attendanceTable;
    private DefaultTableModel tableModel;

    public MyAttendancePanel(int userId) {
        this.studentUserId = userId;
        setLayout(new BorderLayout(10, 10));
        
        // --- Center Panel (Attendance Table) ---
        String[] columnNames = {"Date", "Subject", "Status"};
        
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // Make table read-only
            }
        };
        
        attendanceTable = new JTable(tableModel);
        JScrollPane scrollPane = new JScrollPane(attendanceTable);
        add(scrollPane, BorderLayout.CENTER);

        // Load the data
        loadAttendanceData();
    }

    private void loadAttendanceData() {
        // This query joins attendance, subjects, and students
        // to get all records for the currently logged-in user.
        String sql = "SELECT " +
                     "    a.attendance_date, " +
                     "    sub.subject_name, " +
                     "    a.status " +
                     "FROM attendance a " +
                     "JOIN subjects sub ON a.subject_id = sub.subject_id " +
                     "JOIN students s ON a.student_id = s.student_id " +
                     "WHERE s.user_id = ? " +
                     "ORDER BY a.attendance_date DESC, sub.subject_name"; // Show most recent first

        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, studentUserId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Vector<Object> row = new Vector<>();
                    row.add(rs.getDate("attendance_date")); // Get date object
                    row.add(rs.getString("subject_name"));
                    row.add(rs.getString("status"));
                    tableModel.addRow(row);
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            // Show error in the table
            tableModel.addRow(new Object[]{"Error", "loading", "data"});
        }
    }
}