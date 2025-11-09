import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Vector;

public class AttendancePanel extends JPanel {

    // GUI Components
    private JComboBox<Integer> dayComboBox;
    private JComboBox<Integer> monthComboBox;
    private JComboBox<Integer> yearComboBox;
    private JComboBox<String> sectionComboBox;
    private JComboBox<String> subjectComboBox;
    private JButton loadButton;
    private JButton saveButton;
    private JTable attendanceTable;
    private DefaultTableModel tableModel;

    public AttendancePanel() {
        setLayout(new BorderLayout(10, 10));

        // --- 1. Top Panel (Controls) ---
        JPanel topPanel = new JPanel();
        // Use GridBagLayout for a neat form
        topPanel.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Date Selection
        gbc.gridx = 0; gbc.gridy = 0;
        topPanel.add(new JLabel("Date:"), gbc);
        
        LocalDate today = LocalDate.now();
        dayComboBox = new JComboBox<>();
        monthComboBox = new JComboBox<>();
        yearComboBox = new JComboBox<>();
        populateDatePickers(today);

        JPanel datePanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        datePanel.add(dayComboBox);
        datePanel.add(monthComboBox);
        datePanel.add(yearComboBox);
        gbc.gridx = 1; gbc.gridy = 0;
        topPanel.add(datePanel, gbc);

        // Section Selection
        gbc.gridx = 0; gbc.gridy = 1;
        topPanel.add(new JLabel("Section:"), gbc);
        gbc.gridx = 1; gbc.gridy = 1;
        sectionComboBox = new JComboBox<>();
        topPanel.add(sectionComboBox, gbc);

        // Subject Selection
        gbc.gridx = 0; gbc.gridy = 2;
        topPanel.add(new JLabel("Subject:"), gbc);
        gbc.gridx = 1; gbc.gridy = 2;
        subjectComboBox = new JComboBox<>();
        topPanel.add(subjectComboBox, gbc);

        // Load Button
        gbc.gridx = 1; gbc.gridy = 3;
        gbc.anchor = GridBagConstraints.EAST;
        loadButton = new JButton("Load Students");
        topPanel.add(loadButton, gbc);

        add(topPanel, BorderLayout.NORTH);

        // --- 2. Center Panel (Attendance Table) ---
        String[] columnNames = {"Student ID", "Full Name", "Roll Number", "Status"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                // Only the "Status" column (index 3) is editable
                return column == 3;
            }
        };
        attendanceTable = new JTable(tableModel);

        // *** This is the key part for the dropdown in the table ***
        TableColumn statusColumn = attendanceTable.getColumnModel().getColumn(3);
        String[] statuses = {"Present", "Absent"};
        JComboBox<String> statusComboBox = new JComboBox<>(statuses);
        statusColumn.setCellEditor(new DefaultCellEditor(statusComboBox));
        // **********************************************************

        JScrollPane scrollPane = new JScrollPane(attendanceTable);
        add(scrollPane, BorderLayout.CENTER);

        // --- 3. Bottom Panel (Save Button) ---
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        saveButton = new JButton("Save Attendance");
        bottomPanel.add(saveButton);
        add(bottomPanel, BorderLayout.SOUTH);

        // --- 4. Load Initial Data & Add Listeners ---
        loadSections();

        // When a section is chosen, load its subjects
        sectionComboBox.addActionListener(e -> loadSubjects());
        
        // When "Load" is clicked, fetch students and their attendance
        loadButton.addActionListener(e -> loadStudentAttendance());
        
        // When "Save" is clicked, update the database
        saveButton.addActionListener(e -> saveAttendance());
    }
    
    private void populateDatePickers(LocalDate today) {
        // Simple date picker. For a real app, use JDatePicker.
        for (int i = 1; i <= 31; i++) dayComboBox.addItem(i);
        for (int i = 1; i <= 12; i++) monthComboBox.addItem(i);
        for (int i = 2020; i <= today.getYear() + 1; i++) yearComboBox.addItem(i);
        
        dayComboBox.setSelectedItem(today.getDayOfMonth());
        monthComboBox.setSelectedItem(today.getMonthValue());
        yearComboBox.setSelectedItem(today.getYear());
    }

    private void loadSections() {
        String sql = "SELECT section_name FROM sections ORDER BY section_name";
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            
            sectionComboBox.removeAllItems();
            sectionComboBox.addItem("-- Select Section --");
            while (rs.next()) {
                sectionComboBox.addItem(rs.getString("section_name"));
            }
        } catch (SQLException ex) {
            // ***FIX 1***
            showError("Error loading sections: " + ex.getMessage(), ex);
        }
    }

    private void loadSubjects() {
        String selectedSection = (String) sectionComboBox.getSelectedItem();
        subjectComboBox.removeAllItems(); // Clear previous subjects
        
        if (selectedSection == null || selectedSection.equals("-- Select Section --")) {
            return;
        }
        
        String sql = "SELECT sub.subject_name " +
                     "FROM subjects sub " +
                     "JOIN section_subjects ss ON sub.subject_id = ss.subject_id " +
                     "JOIN sections sec ON ss.section_id = sec.section_id " +
                     "WHERE sec.section_name = ?";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setString(1, selectedSection);
            try (ResultSet rs = stmt.executeQuery()) {
                subjectComboBox.addItem("-- Select Subject --");
                while (rs.next()) {
                    subjectComboBox.addItem(rs.getString("subject_name"));
                }
            }
        } catch (SQLException ex) {
            // ***FIX 2***
            showError("Error loading subjects: " + ex.getMessage(), ex);
        }
    }

    private void loadStudentAttendance() {
        tableModel.setRowCount(0); // Clear table
        
        // 1. Get all selected values
        String sectionName = (String) sectionComboBox.getSelectedItem();
        String subjectName = (String) subjectComboBox.getSelectedItem();
        
        if (isNotSelected(sectionName, "-- Select Section --") || isNotSelected(subjectName, "-- Select Subject --")) {
            JOptionPane.showMessageDialog(this, "Please select a section and subject.",
                    "Missing Info", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        String selectedDate = String.format("%d-%02d-%02d",
                (int) yearComboBox.getSelectedItem(),
                (int) monthComboBox.getSelectedItem(),
                (int) dayComboBox.getSelectedItem());

        // 2. This query is the core. It uses a LEFT JOIN.
        // It gets ALL students from the section, and *if* an attendance
        // record exists for that day/subject, it joins that too.
        String sql = "SELECT s.student_id, s.full_name, s.roll_number, a.status " +
                     "FROM students s " +
                     "JOIN sections sec ON s.section_id = sec.section_id " +
                     "JOIN subjects sub ON sub.subject_name = ? " +
                     "LEFT JOIN attendance a ON s.student_id = a.student_id " +
                     "    AND a.subject_id = sub.subject_id " +
                     "    AND a.attendance_date = ? " +
                     "WHERE sec.section_name = ?";

        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, subjectName);
            stmt.setString(2, selectedDate);
            stmt.setString(3, sectionName);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Vector<Object> row = new Vector<>();
                    row.add(rs.getInt("student_id"));
                    row.add(rs.getString("full_name"));
                    row.add(rs.getString("roll_number"));
                    
                    String status = rs.getString("status");
                    // If status is NULL (no record found), default to "Present"
                    row.add(status == null ? "Present" : status); 
                    
                    tableModel.addRow(row);
                }
            }
        } catch (SQLException ex) {
            // ***FIX 3***
            showError("Error loading student attendance: " + ex.getMessage(), ex);
        }
    }
    
    private void saveAttendance() {
        // 1. Get date and subject
        String subjectName = (String) subjectComboBox.getSelectedItem();
        if (isNotSelected(subjectName, "-- Select Subject --")) {
            JOptionPane.showMessageDialog(this, "Please select a subject.",
                    "Missing Info", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        String selectedDate = String.format("%d-%02d-%02d",
                (int) yearComboBox.getSelectedItem(),
                (int) monthComboBox.getSelectedItem(),
                (int) dayComboBox.getSelectedItem());
        
        // 2. This is the "UPSERT" query.
        // Because of the UNIQUE KEY we added to the table, this
        // will INSERT a new record, or UPDATE the 'status' if a
        // record for that student/subject/date already exists.
        String sql = "INSERT INTO attendance (student_id, subject_id, attendance_date, status) " +
                     "VALUES (?, (SELECT subject_id FROM subjects WHERE subject_name = ?), ?, ?) " +
                     "ON DUPLICATE KEY UPDATE status = VALUES(status)";
        
        Connection conn = null;
        try {
            conn = DatabaseConnector.getConnection();
            conn.setAutoCommit(false); // Start transaction

            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                
                // 3. Loop through the JTable and add each row to the batch
                for (int i = 0; i < tableModel.getRowCount(); i++) {
                    int studentId = (int) tableModel.getValueAt(i, 0);
                    String status = (String) tableModel.getValueAt(i, 3);
                    
                    stmt.setInt(1, studentId);
                    stmt.setString(2, subjectName);
                    stmt.setString(3, selectedDate);
                    stmt.setString(4, status);
                    
                    stmt.addBatch(); // Add this query to the batch
                }
                
                // 4. Execute the batch
                stmt.executeBatch();
                conn.commit(); // Commit the transaction
                
                JOptionPane.showMessageDialog(this, "Attendance saved successfully!");
            }
            
        } catch (SQLException ex) {
            try { if (conn != null) conn.rollback(); } catch (SQLException e) { e.printStackTrace(); }
            // ***FIX 4***
            showError("Error saving attendance: " + ex.getMessage(), ex);
        } finally {
            try { if (conn != null) conn.setAutoCommit(true); conn.close(); } catch (SQLException e) { e.printStackTrace(); }
        }
    }

    // ***FIX 5 (THE METHOD ITSELF)***
    // Helper methods
    private void showError(String message, Exception ex) {
        JOptionPane.showMessageDialog(this, message, "Database Error", JOptionPane.ERROR_MESSAGE);
        if (ex != null) {
            ex.printStackTrace();
        }
    }
    
    private boolean isNotSelected(String item, String prompt) {
        return item == null || item.equals(prompt);
    }
}