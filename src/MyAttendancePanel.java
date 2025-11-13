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
        
        String[] columnNames = {"Date", "Subject", "Status"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; 
            }
        };
        
        attendanceTable = new JTable(tableModel);
        JScrollPane scrollPane = new JScrollPane(attendanceTable);
        add(scrollPane, BorderLayout.CENTER);

        loadAttendanceData(); // Now a SwingWorker
    }

    public void loadAttendanceData() {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        tableModel.setRowCount(0);

        SwingWorker<Vector<Vector<Object>>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<Vector<Object>> doInBackground() throws Exception {
                Vector<Vector<Object>> rows = new Vector<>();
                String sql = "SELECT a.attendance_date, sub.subject_name, a.status " +
                             "FROM attendance a " +
                             "JOIN subjects sub ON a.subject_id = sub.subject_id " +
                             "JOIN students s ON a.student_id = s.student_id " +
                             "WHERE s.user_id = ? " +
                             "ORDER BY a.attendance_date DESC, sub.subject_name";

                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, studentUserId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        while (rs.next()) {
                            Vector<Object> row = new Vector<>();
                            row.add(rs.getDate("attendance_date"));
                            row.add(rs.getString("subject_name"));
                            row.add(rs.getString("status"));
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
                    tableModel.addRow(new Object[]{"Error", "loading", "data"});
                } finally {
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        };
        worker.execute();
    }
}