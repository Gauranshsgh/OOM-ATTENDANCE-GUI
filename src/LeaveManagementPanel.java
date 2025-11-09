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
        requestTable.removeColumn(requestTable.getColumnModel().getColumn(0));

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
        loadPendingRequests();

        approveButton.addActionListener(e -> updateRequestStatus("Approved"));
        rejectButton.addActionListener(e -> updateRequestStatus("Rejected"));
    }

    private void loadPendingRequests() {
        tableModel.setRowCount(0); // Clear table
        
        // This query joins to get the student's name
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
                tableModel.addRow(row);
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void updateRequestStatus(String newStatus) {
        int selectedRow = requestTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select a request to " + newStatus.toLowerCase() + ".", "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        // Get the hidden leave_id from the model
        int leaveId = (int) tableModel.getValueAt(selectedRow, 0);

        String sql = "UPDATE leave_requests SET status = ? WHERE leave_id = ?";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, newStatus);
            stmt.setInt(2, leaveId);
            
            stmt.executeUpdate();
            JOptionPane.showMessageDialog(this, "Request " + newStatus.toLowerCase() + " successfully.");
            loadPendingRequests(); // Refresh the table
            
        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error updating status: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}