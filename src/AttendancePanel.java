import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Vector;
import java.util.List; // <-- NEW IMPORT
import java.util.ArrayList; // <-- NEW IMPORT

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

    // A simple helper class to hold attendance data for the worker
    private static class AttendanceRecord {
        int studentId;
        String status;
        public AttendanceRecord(int id, String status) {
            this.studentId = id;
            this.status = status;
        }
    }

    public AttendancePanel() {
        setLayout(new BorderLayout(10, 10));

        // --- 1. Top Panel (Controls) ---
        JPanel topPanel = new JPanel();
        topPanel.setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // ... (All your component initializations are the same) ...
        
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
                return column == 3;
            }
        };
        attendanceTable = new JTable(tableModel);
        TableColumn statusColumn = attendanceTable.getColumnModel().getColumn(3);
        String[] statuses = {"Present", "Absent"};
        JComboBox<String> statusComboBox = new JComboBox<>(statuses);
        statusColumn.setCellEditor(new DefaultCellEditor(statusComboBox));
        
        JScrollPane scrollPane = new JScrollPane(attendanceTable);
        add(scrollPane, BorderLayout.CENTER);

        // --- 3. Bottom Panel (Save Button) ---
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        saveButton = new JButton("Save Attendance");
        bottomPanel.add(saveButton);
        add(bottomPanel, BorderLayout.SOUTH);

        // --- 4. Load Initial Data & Add Listeners ---
        loadSections(); // This is now a SwingWorker

        sectionComboBox.addActionListener(e -> loadSubjects()); // This is now a SwingWorker
        loadButton.addActionListener(e -> loadStudentAttendance()); // This is now a SwingWorker
        saveButton.addActionListener(e -> saveAttendance()); // This is now a SwingWorker
    }
    
    private void populateDatePickers(LocalDate today) {
        for (int i = 1; i <= 31; i++) dayComboBox.addItem(i);
        for (int i = 1; i <= 12; i++) monthComboBox.addItem(i);
        for (int i = 2020; i <= today.getYear() + 1; i++) yearComboBox.addItem(i);
        
        dayComboBox.setSelectedItem(today.getDayOfMonth());
        monthComboBox.setSelectedItem(today.getMonthValue());
        yearComboBox.setSelectedItem(today.getYear());
    }

    // --- REFACTORED loadSections ---
    private void loadSections() {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        
        SwingWorker<Vector<String>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<String> doInBackground() throws Exception {
                Vector<String> sections = new Vector<>();
                String sql = "SELECT section_name FROM sections ORDER BY section_name";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql);
                     ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        sections.add(rs.getString("section_name"));
                    }
                }
                return sections;
            }

            @Override
            protected void done() {
                try {
                    sectionComboBox.removeAllItems();
                    sectionComboBox.addItem("-- Select Section --");
                    Vector<String> sections = get();
                    for (String section : sections) {
                        sectionComboBox.addItem(section);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                } finally {
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        };
        worker.execute();
    }

    // --- REFACTORED loadSubjects ---
    private void loadSubjects() {
        String selectedSection = (String) sectionComboBox.getSelectedItem();
        if (isNotSelected(selectedSection, "-- Select Section --")) {
            subjectComboBox.removeAllItems();
            return;
        }

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        SwingWorker<Vector<String>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<String> doInBackground() throws Exception {
                Vector<String> subjects = new Vector<>();
                String sql = "SELECT sub.subject_name " +
                             "FROM subjects sub " +
                             "JOIN section_subjects ss ON sub.subject_id = ss.subject_id " +
                             "JOIN sections sec ON ss.section_id = sec.section_id " +
                             "WHERE sec.section_name = ?";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, selectedSection);
                    try (ResultSet rs = stmt.executeQuery()) {
                        while (rs.next()) {
                            subjects.add(rs.getString("subject_name"));
                        }
                    }
                }
                return subjects;
            }

            @Override
            protected void done() {
                try {
                    subjectComboBox.removeAllItems();
                    subjectComboBox.addItem("-- Select Subject --");
                    Vector<String> subjects = get();
                    for (String subject : subjects) {
                        subjectComboBox.addItem(subject);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                } finally {
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        };
        worker.execute();
    }

    // --- REFACTORED loadStudentAttendance ---
    private void loadStudentAttendance() {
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

        loadButton.setEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        tableModel.setRowCount(0); // Clear table

        SwingWorker<Vector<Vector<Object>>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<Vector<Object>> doInBackground() throws Exception {
                Vector<Vector<Object>> rows = new Vector<>();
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
                            row.add(status == null ? "Present" : status); 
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
                    showError("Error loading student attendance: " + ex.getMessage(), ex);
                } finally {
                    loadButton.setEnabled(true);
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        };
        worker.execute();
    }
    
    // --- REFACTORED saveAttendance ---
    private void saveAttendance() {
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
        
        // 1. Read all data from the JTable (UI work)
        List<AttendanceRecord> records = new ArrayList<>();
        for (int i = 0; i < tableModel.getRowCount(); i++) {
            int studentId = (int) tableModel.getValueAt(i, 0);
            String status = (String) tableModel.getValueAt(i, 3);
            records.add(new AttendanceRecord(studentId, status));
        }

        // 2. Disable UI
        saveButton.setEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

        // 3. Start background worker
        AttendanceSaveWorker worker = new AttendanceSaveWorker(records, subjectName, selectedDate);
        worker.execute();
    }
    
    // --- NEW SwingWorker class for SAVING ---
    private class AttendanceSaveWorker extends SwingWorker<Boolean, Void> {
        private List<AttendanceRecord> records;
        private String subjectName;
        private String selectedDate;
        private String errorMessage;

        public AttendanceSaveWorker(List<AttendanceRecord> records, String subject, String date) {
            this.records = records;
            this.subjectName = subject;
            this.selectedDate = date;
        }

        @Override
        protected Boolean doInBackground() throws Exception {
            String sql = "INSERT INTO attendance (student_id, subject_id, attendance_date, status) " +
                         "VALUES (?, (SELECT subject_id FROM subjects WHERE subject_name = ?), ?, ?) " +
                         "ON DUPLICATE KEY UPDATE status = VALUES(status)";
            
            Connection conn = null;
            try {
                conn = DatabaseConnector.getConnection();
                conn.setAutoCommit(false); 
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    for (AttendanceRecord record : records) {
                        stmt.setInt(1, record.studentId);
                        stmt.setString(2, subjectName);
                        stmt.setString(3, selectedDate);
                        stmt.setString(4, record.status);
                        stmt.addBatch();
                    }
                    stmt.executeBatch();
                    conn.commit(); 
                    return true; // Success
                }
            } catch (SQLException ex) {
                try { if (conn != null) conn.rollback(); } catch (SQLException e) { e.printStackTrace(); }
                this.errorMessage = "Error saving attendance: " + ex.getMessage();
                ex.printStackTrace();
                return false; // Failure
            } finally {
                try { if (conn != null) conn.setAutoCommit(true); conn.close(); } catch (SQLException e) { e.printStackTrace(); }
            }
        }

        @Override
        protected void done() {
            // This runs back on the UI thread
            try {
                boolean success = get();
                if (success) {
                    JOptionPane.showMessageDialog(AttendancePanel.this, "Attendance saved successfully!");
                } else {
                    JOptionPane.showMessageDialog(AttendancePanel.this, errorMessage, "Database Error", JOptionPane.ERROR_MESSAGE);
                }
            } catch (Exception ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(AttendancePanel.this, "An unexpected error occurred: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            } finally {
                saveButton.setEnabled(true);
                setCursor(Cursor.getDefaultCursor());
            }
        }
    }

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