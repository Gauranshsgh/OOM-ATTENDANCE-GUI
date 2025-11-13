import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Vector;

public class LeaveManagementPanel extends JPanel {

    private JTable requestTable;
    private DefaultTableModel tableModel;
    private JButton approveButton;
    private JButton rejectButton;

    public LeaveManagementPanel() {
        setLayout(new BorderLayout(10, 10));

        // --- 1. Center Panel (Requests Table) ---
        String[] columnNames = {"Request ID", "Student Name", "Start Date", "End Date", "Reason"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            public boolean isCellEditable(int row, int col) { return false; }
        };
        requestTable = new JTable(tableModel);
        requestTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        
        // Hide the ID column (it's for logic, not display)
        requestTable.getColumnModel().getColumn(0).setMinWidth(0);
        requestTable.getColumnModel().getColumn(0).setMaxWidth(0);
        requestTable.getColumnModel().getColumn(0).setWidth(0);

        JScrollPane scrollPane = new JScrollPane(requestTable);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Pending Leave Requests"));
        add(scrollPane, BorderLayout.CENTER);

        // --- 2. Bottom Panel (Buttons) ---
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        approveButton = new JButton("Approve Selected");
        rejectButton = new JButton("Reject Selected");
        buttonPanel.add(approveButton);
        buttonPanel.add(rejectButton);
        add(buttonPanel, BorderLayout.SOUTH);

        // --- 3. Load Data & Listeners ---
        loadPendingRequests(); // Now a SwingWorker

        approveButton.addActionListener(e -> updateRequestStatus("Approved")); // Now a SwingWorker
        rejectButton.addActionListener(e -> updateRequestStatus("Rejected")); // Now a SwingWorker
    }

    private void setControlsEnabled(boolean enabled) {
        approveButton.setEnabled(enabled);
        rejectButton.setEnabled(enabled);
        requestTable.setEnabled(enabled);
        setCursor(enabled ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    }

    // --- REFACTORED loadPendingRequests ---
    public void loadPendingRequests() {
        setControlsEnabled(false);
        tableModel.setRowCount(0); // Clear table
        
        SwingWorker<Vector<Vector<Object>>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<Vector<Object>> doInBackground() throws Exception {
                Vector<Vector<Object>> rows = new Vector<>();
                String sql = "SELECT l.leave_id, s.full_name, l.start_date, l.end_date, l.reason " +
                             "FROM leave_requests l " +
                             "JOIN students s ON l.student_id = s.student_id " +
                             "WHERE l.status = 'Pending' ORDER BY l.requested_on";
                
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql);
                     ResultSet rs = stmt.executeQuery()) {
                    
                    while (rs.next()) {
                        Vector<Object> row = new Vector<>();
                        row.add(rs.getInt("leave_id")); // Hidden ID
                        row.add(rs.getString("full_name"));
                        row.add(rs.getDate("start_date"));
                        row.add(rs.getDate("end_date"));
                        row.add(rs.getString("reason"));
                        rows.add(row);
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
                    JOptionPane.showMessageDialog(LeaveManagementPanel.this, "Error loading requests: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
                } finally {
                    setControlsEnabled(true);
                }
            }
        };
        worker.execute();
    }

    // --- REFACTORED updateRequestStatus ---
    private void updateRequestStatus(String newStatus) {
        int selectedRow = requestTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select a request to " + newStatus.toLowerCase() + ".", "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        // Get the hidden leave_id from the model
        int leaveId = (int) tableModel.getValueAt(selectedRow, 0);

        setControlsEnabled(false);

        SwingWorker<Boolean, Void> worker = new SwingWorker<>() {
            private String errorMessage = null;

            @Override
            protected Boolean doInBackground() throws Exception {
                String sql = "UPDATE leave_requests SET status = ? WHERE leave_id = ?";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, newStatus);
                    stmt.setInt(2, leaveId);
                    stmt.executeUpdate();
                    return true;
                } catch (SQLException ex) {
                    errorMessage = "Error updating status: " + ex.getMessage();
                    ex.printStackTrace();
                    return false;
                }
            }

            @Override
            protected void done() {
                try {
                    boolean success = get();
                    if (success) {
                        JOptionPane.showMessageDialog(LeaveManagementPanel.this, "Request " + newStatus.toLowerCase() + " successfully.");
                        loadPendingRequests(); // Refresh the table
                    } else {
                        JOptionPane.showMessageDialog(LeaveManagementPanel.this, errorMessage, "Database Error", JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                } finally {
                    // loadPendingRequests() will re-enable controls
                }
            }
        };
        worker.execute();
    }
}