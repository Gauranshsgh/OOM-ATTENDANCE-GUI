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

    // GUI Components for applying
    private JComboBox<Integer> startDay, startMonth, startYear;
    private JComboBox<Integer> endDay, endMonth, endYear;
    private JTextArea reasonArea;
    private JButton submitButton;

    // GUI Components for viewing status
    private JTable statusTable;
    private DefaultTableModel tableModel;

    public StudentLeavePanel(int userId) {
        this.studentUserId = userId;
        setLayout(new BorderLayout(10, 10));

        // --- 1. Top Panel (Application Form) ---
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createTitledBorder("Apply for Leave"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        // Start Date
        gbc.gridx = 0; gbc.gridy = 0;
        formPanel.add(new JLabel("Start Date:"), gbc);
        JPanel startDatePanel = createDatePanel();
        startDay = (JComboBox<Integer>) startDatePanel.getComponent(0);
        startMonth = (JComboBox<Integer>) startDatePanel.getComponent(1);
        startYear = (JComboBox<Integer>) startDatePanel.getComponent(2);
        gbc.gridx = 1;
        formPanel.add(startDatePanel, gbc);

        // End Date
        gbc.gridx = 0; gbc.gridy = 1;
        formPanel.add(new JLabel("End Date:"), gbc);
        JPanel endDatePanel = createDatePanel();
        endDay = (JComboBox<Integer>) endDatePanel.getComponent(0);
        endMonth = (JComboBox<Integer>) endDatePanel.getComponent(1);
        endYear = (JComboBox<Integer>) endDatePanel.getComponent(2);
        gbc.gridx = 1;
        formPanel.add(endDatePanel, gbc);

        // Reason
        gbc.gridx = 0; gbc.gridy = 2;
        formPanel.add(new JLabel("Reason:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        reasonArea = new JTextArea(4, 30);
        formPanel.add(new JScrollPane(reasonArea), gbc);

        // Submit Button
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

        // --- 3. Load Data ---
        fetchStudentId(); // We need this to make requests
        loadLeaveStatus();

        // --- 4. Listeners ---
        submitButton.addActionListener(e -> submitLeaveRequest());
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

    private void fetchStudentId() {
        // We have the user_id, but the leave_requests table needs the student_id
        String sql = "SELECT student_id FROM students WHERE user_id = ?";
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, studentUserId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    this.studentId = rs.getInt("student_id");
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void loadLeaveStatus() {
        tableModel.setRowCount(0); // Clear table
        String sql = "SELECT start_date, end_date, reason, status FROM leave_requests WHERE student_id = ? ORDER BY requested_on DESC";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, this.studentId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Vector<Object> row = new Vector<>();
                    row.add(rs.getDate("start_date"));
                    row.add(rs.getDate("end_date"));
                    row.add(rs.getString("reason"));
                    row.add(rs.getString("status"));
                    tableModel.addRow(row);
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void submitLeaveRequest() {
        String startDate = String.format("%d-%02d-%02d",
                (int) startYear.getSelectedItem(),
                (int) startMonth.getSelectedItem(),
                (int) startDay.getSelectedItem());
        
        String endDate = String.format("%d-%02d-%02d",
                (int) endYear.getSelectedItem(),
                (int) endMonth.getSelectedItem(),
                (int) endDay.getSelectedItem());
        
        String reason = reasonArea.getText();

        if (reason.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Reason for leave is required.", "Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String sql = "INSERT INTO leave_requests (student_id, start_date, end_date, reason) VALUES (?, ?, ?, ?)";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, this.studentId);
            stmt.setString(2, startDate);
            stmt.setString(3, endDate);
            stmt.setString(4, reason);
            
            stmt.executeUpdate();
            JOptionPane.showMessageDialog(this, "Leave request submitted successfully.");
            reasonArea.setText("");
            loadLeaveStatus(); // Refresh the table
            
        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error submitting request: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}