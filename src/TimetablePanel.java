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
        
        String[] columnNames = {"Day of Week", "Start Time", "End Time", "Subject"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; 
            }
        };
        
        timetableTable = new JTable(tableModel);
        JScrollPane scrollPane = new JScrollPane(timetableTable);
        add(scrollPane, BorderLayout.CENTER);

        loadTimetable(); // Now a SwingWorker
    }

    public void loadTimetable() {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        tableModel.setRowCount(0);

        SwingWorker<Vector<Vector<Object>>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<Vector<Object>> doInBackground() throws Exception {
                Vector<Vector<Object>> rows = new Vector<>();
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
                    tableModel.addRow(new Object[]{"Error", "loading", "data", ""});
                } finally {
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        };
        worker.execute();
    }
}