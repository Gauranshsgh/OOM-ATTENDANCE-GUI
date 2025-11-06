import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Vector;

public class TimetablePanel extends JPanel {

    private int studentUserId;
    private JTable timetableTable;
    private DefaultTableModel tableModel;

    public TimetablePanel(int userId) {
        this.studentUserId = userId;
        setLayout(new BorderLayout(10, 10));
        
        // --- Center Panel (Timetable) ---
        String[] columnNames = {"Day of Week", "Start Time", "End Time", "Subject"};
        
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // Make table read-only
            }
        };
        
        timetableTable = new JTable(tableModel);
        JScrollPane scrollPane = new JScrollPane(timetableTable);
        add(scrollPane, BorderLayout.CENTER);

        // Load the data
        loadTimetable();
    }

    private void loadTimetable() {
        // This query finds the timetable for the student's section.
        // It uses a subquery to find the student's section_id.
        // TIME_FORMAT() makes the time look nice (e.g., "09:00 AM")
        String sql = "SELECT " +
                     "    tt.day_of_week, " +
                     "    TIME_FORMAT(tt.start_time, '%h:%i %p') as start, " +
                     "    TIME_FORMAT(tt.end_time, '%h:%i %p') as end, " +
                     "    sub.subject_name " +
                     "FROM timetable tt " +
                     "JOIN subjects sub ON tt.subject_id = sub.subject_id " +
                     "WHERE tt.section_id = (SELECT section_id FROM students WHERE user_id = ?) " +
                     "ORDER BY FIELD(tt.day_of_week, 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'), tt.start_time";

        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, studentUserId);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Vector<Object> row = new Vector<>();
                    row.add(rs.getString("day_of_week"));
                    row.add(rs.getString("start"));
                    row.add(rs.getString("end"));
                    row.add(rs.getString("subject_name"));
                    tableModel.addRow(row);
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            // Show error in the table
            tableModel.addRow(new Object[]{"Error", "loading", "data", ex.getMessage()});
        }
    }
}