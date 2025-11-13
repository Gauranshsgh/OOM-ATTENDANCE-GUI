import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Vector;

public class StudentLeavePanel extends JPanel {

    private int studentUserId;
    private int studentId; // The student's primary key

    private JComboBox<Integer> startDay, startMonth, startYear;
    private JComboBox<Integer> endDay, endMonth, endYear;
    private JTextArea reasonArea;
    private JButton submitButton;
    private JTable statusTable;
    private DefaultTableModel tableModel;
    private JPanel formPanel; // Panel to disable

    public StudentLeavePanel(int userId) {
        this.studentUserId = userId;
        setLayout(new BorderLayout(10, 10));

        // --- 1. Top Panel (Application Form) ---
        formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createTitledBorder("Apply for Leave"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0; gbc.gridy = 0;
        formPanel.add(new JLabel("Start Date:"), gbc);
        JPanel startDatePanel = createDatePanel();
        startDay = (JComboBox<Integer>) startDatePanel.getComponent(0);
        startMonth = (JComboBox<Integer>) startDatePanel.getComponent(1);
        startYear = (JComboBox<Integer>) startDatePanel.getComponent(2);
        gbc.gridx = 1; formPanel.add(startDatePanel, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        formPanel.add(new JLabel("End Date:"), gbc);
        JPanel endDatePanel = createDatePanel();
        endDay = (JComboBox<Integer>) endDatePanel.getComponent(0);
        endMonth = (JComboBox<Integer>) endDatePanel.getComponent(1);
        endYear = (JComboBox<Integer>) endDatePanel.getComponent(2);
        gbc.gridx = 1; formPanel.add(endDatePanel, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        formPanel.add(new JLabel("Reason:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        reasonArea = new JTextArea(4, 30);
        formPanel.add(new JScrollPane(reasonArea), gbc);

        gbc.gridx = 1; gbc.gridy = 3; gbc.gridwidth = 1;
        gbc.anchor = GridBagConstraints.EAST;
        submitButton = new JButton("Submit Request");
        formPanel.add(submitButton, gbc);

        add(formPanel, BorderLayout.NORTH);

        // --- 2. Center Panel (Status Table) ---
        String[] columnNames = {"Start Date", "End Date", "Reason", "Status"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            public boolean isCellEditable(int row, int col) { return false; }
        };
        statusTable = new JTable(tableModel);
        JScrollPane scrollPane = new JScrollPane(statusTable);
        scrollPane.setBorder(BorderFactory.createTitledBorder("My Leave Requests"));
        add(scrollPane, BorderLayout.CENTER);

        submitButton.addActionListener(e -> submitLeaveRequest());
        fetchStudentId(); // This will now chain-load leave status
    }

    private void setControlsEnabled(boolean enabled) {
        // Disable all components in the form panel
        for (Component c : formPanel.getComponents()) {
            c.setEnabled(enabled);
        }
        statusTable.setEnabled(enabled);
        setCursor(enabled ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    }

    private JPanel createDatePanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        LocalDate today = LocalDate.now();
        
        JComboBox<Integer> day = new JComboBox<>();
        for (int i = 1; i <= 31; i++) day.addItem(i);
        day.setSelectedItem(today.getDayOfMonth());
        
        JComboBox<Integer> month = new JComboBox<>();
        for (int i = 1; i <= 12; i++) month.addItem(i);
        month.setSelectedItem(today.getMonthValue());
        
        JComboBox<Integer> year = new JComboBox<>();
        for (int i = 2024; i <= today.getYear() + 1; i++) year.addItem(i);
        year.setSelectedItem(today.getYear());
        
        panel.add(day);
        panel.add(month);
        panel.add(year);
        return panel;
    }

    public void fetchStudentId() {
        setControlsEnabled(false);
        SwingWorker<Integer, Void> worker = new SwingWorker<>() {
            @Override
            protected Integer doInBackground() throws Exception {
                String sql = "SELECT student_id FROM students WHERE user_id = ?";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, studentUserId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            return rs.getInt("student_id");
                        }
                    }
                }
                return -1; // Not found
            }

            @Override
            protected void done() {
                try {
                    studentId = get();
                    if (studentId != -1) {
                        loadLeaveStatus(); // Now load status
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    setControlsEnabled(true);
                }
                // setControlsEnabled(true) will be called by loadLeaveStatus
            }
        };
        worker.execute();
    }

    private void loadLeaveStatus() {
        tableModel.setRowCount(0); 
        
        SwingWorker<Vector<Vector<Object>>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<Vector<Object>> doInBackground() throws Exception {
                Vector<Vector<Object>> rows = new Vector<>();
                String sql = "SELECT start_date, end_date, reason, status FROM leave_requests WHERE student_id = ? ORDER BY requested_on DESC";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, studentId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        while (rs.next()) {
                            Vector<Object> row = new Vector<>();
                            row.add(rs.getDate("start_date"));
                            row.add(rs.getDate("end_date"));
                            row.add(rs.getString("reason"));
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
                } finally {
                    setControlsEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private void submitLeaveRequest() {
        String startDate = String.format("%d-%02d-%02d", (int) startYear.getSelectedItem(), (int) startMonth.getSelectedItem(), (int) startDay.getSelectedItem());
        String endDate = String.format("%d-%02d-%02d", (int) endYear.getSelectedItem(), (int) endMonth.getSelectedItem(), (int) endDay.getSelectedItem());
        String reason = reasonArea.getText();

        if (reason.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Reason for leave is required.", "Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        setControlsEnabled(false);

        SwingWorker<Boolean, Void> worker = new SwingWorker<>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                String sql = "INSERT INTO leave_requests (student_id, start_date, end_date, reason) VALUES (?, ?, ?, ?)";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, studentId);
                    stmt.setString(2, startDate);
                    stmt.setString(3, endDate);
                    stmt.setString(4, reason);
                    stmt.executeUpdate();
                    return true;
                }
            }

            @Override
            protected void done() {
                try {
                    boolean success = get();
                    if (success) {
                        JOptionPane.showMessageDialog(StudentLeavePanel.this, "Leave request submitted successfully.");
                        reasonArea.setText("");
                        loadLeaveStatus(); // Refresh the table
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(StudentLeavePanel.this, "Error submitting request: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
                }
                // loadLeaveStatus will re-enable controls
            }
        };
        worker.execute();
    }
}