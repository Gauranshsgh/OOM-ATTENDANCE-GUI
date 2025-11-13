import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Vector;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.File;
import java.io.FileInputStream;
import javax.swing.JFileChooser;
import java.sql.Statement;

public class StudentManagementPanel extends JPanel {

    private JComboBox<String> sectionComboBox;
    private JTable studentTable;
    private DefaultTableModel tableModel;
    private JButton addButton, editButton, deleteButton, importButton;

    public StudentManagementPanel() {
        setLayout(new BorderLayout(10, 10));

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        topPanel.add(new JLabel("Select Section:"));
        sectionComboBox = new JComboBox<>();
        topPanel.add(sectionComboBox);
        
        addButton = new JButton("Add Student");
        editButton = new JButton("Edit Selected");
        deleteButton = new JButton("Delete Selected");
        importButton = new JButton("Import from Excel"); 

        topPanel.add(addButton);
        topPanel.add(editButton);
        topPanel.add(deleteButton);
        topPanel.add(importButton); 
        add(topPanel, BorderLayout.NORTH);
        
        String[] columnNames = {"Student ID", "Full Name", "Roll Number"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; 
            }
        };
        studentTable = new JTable(tableModel);
        studentTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); 
        JScrollPane scrollPane = new JScrollPane(studentTable);
        add(scrollPane, BorderLayout.CENTER);

        loadSections(); // Now a SwingWorker

        sectionComboBox.addActionListener(e -> loadStudents()); // Now a SwingWorker
        addButton.addActionListener(e -> handleAddStudent());
        editButton.addActionListener(e -> handleEditStudent());
        deleteButton.addActionListener(e -> handleDeleteStudent()); // Now a SwingWorker
        importButton.addActionListener(e -> handleBulkImport()); // Now a SwingWorker
    }

    private void setControlsEnabled(boolean enabled) {
        sectionComboBox.setEnabled(enabled);
        addButton.setEnabled(enabled);
        editButton.setEnabled(enabled);
        deleteButton.setEnabled(enabled);
        importButton.setEnabled(enabled);
        studentTable.setEnabled(enabled);
        setCursor(enabled ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    }

    private void loadSections() {
        setControlsEnabled(false);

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
                    sectionComboBox.addItem("-- Select a Section --"); 
                    Vector<String> sections = get();
                    for (String section : sections) {
                        sectionComboBox.addItem(section);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(StudentManagementPanel.this, "Error loading sections: " + ex.getMessage(),
                            "Database Error", JOptionPane.ERROR_MESSAGE);
                } finally {
                    setControlsEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private int getSectionIdByName(String sectionName) {
        String sql = "SELECT section_id FROM sections WHERE section_name = ?";
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, sectionName);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("section_id");
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error finding section ID: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
        return -1;
    }

    private void loadStudents() {
        String selectedSection = (String) sectionComboBox.getSelectedItem();
        if (isNotSelected(selectedSection, "-- Select a Section --")) {
            tableModel.setRowCount(0);
            return;
        }
        
        setControlsEnabled(false);
        tableModel.setRowCount(0);

        SwingWorker<Vector<Vector<Object>>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<Vector<Object>> doInBackground() throws Exception {
                Vector<Vector<Object>> rows = new Vector<>();
                String sql = "SELECT s.student_id, s.full_name, s.roll_number " +
                             "FROM students s " +
                             "JOIN sections sec ON s.section_id = sec.section_id " +
                             "WHERE sec.section_name = ?";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, selectedSection);
                    try (ResultSet rs = stmt.executeQuery()) {
                        while (rs.next()) {
                            Vector<Object> row = new Vector<>();
                            row.add(rs.getInt("student_id"));
                            row.add(rs.getString("full_name"));
                            row.add(rs.getString("roll_number"));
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
                    JOptionPane.showMessageDialog(StudentManagementPanel.this, "Error loading students: " + ex.getMessage(),
                            "Database Error", JOptionPane.ERROR_MESSAGE);
                } finally {
                    setControlsEnabled(true);
                }
            }
        };
        worker.execute();
    }
    
    // --- Button Handlers ---

    private void handleAddStudent() {
        String selectedSectionName = (String) sectionComboBox.getSelectedItem();
        if (isNotSelected(selectedSectionName, "-- Select a Section --")) {
            JOptionPane.showMessageDialog(this, "Please select a section first.", "No Section Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int sectionId = getSectionIdByName(selectedSectionName);
        if (sectionId == -1) return;

        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        AddStudentDialog dialog = new AddStudentDialog(owner, sectionId);
        dialog.setVisible(true); 

        if (dialog.isSavedSuccessfully()) {
            loadStudents(); // Refresh the table
        }
    }

    private void handleEditStudent() {
        int selectedRow = studentTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select a student to edit.", "No Student Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int studentId = (int) tableModel.getValueAt(selectedRow, 0);
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        EditStudentDialog dialog = new EditStudentDialog(owner, studentId);
        dialog.setVisible(true); 

        if (dialog.isSavedSuccessfully()) {
            loadStudents(); // Refresh the table
        }
    }

    private void handleDeleteStudent() {
        int selectedRow = studentTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select a student to delete.", "No Student Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int studentId = (int) tableModel.getValueAt(selectedRow, 0);
        String studentName = (String) tableModel.getValueAt(selectedRow, 1);
        
        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to delete " + studentName + "?\n" +
                "This will also delete their login and attendance records.",
                "Confirm Deletion", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        
        if (confirm != JOptionPane.YES_OPTION) return;

        setControlsEnabled(false);

        SwingWorker<Boolean, Void> worker = new SwingWorker<>() {
            private String errorMessage = null;

            @Override
            protected Boolean doInBackground() throws Exception {
                String sql = "DELETE FROM users WHERE user_id = (SELECT user_id FROM students WHERE student_id = ?)";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, studentId);
                    int rowsAffected = stmt.executeUpdate();
                    return rowsAffected > 0;
                } catch (SQLException ex) {
                    errorMessage = "Error deleting student: " + ex.getMessage();
                    ex.printStackTrace();
                    return false;
                }
            }

            @Override
            protected void done() {
                try {
                    boolean success = get();
                    if (success) {
                        JOptionPane.showMessageDialog(StudentManagementPanel.this, "Student deleted successfully.");
                        loadStudents(); // Refresh
                    } else {
                        JOptionPane.showMessageDialog(StudentManagementPanel.this, errorMessage != null ? errorMessage : "Error: Student not found.",
                                "Deletion Error", JOptionPane.ERROR_MESSAGE);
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
    
    // --- REFACTORED handleBulkImport ---
    private void handleBulkImport() {
        String selectedSectionName = (String) sectionComboBox.getSelectedItem();
        if (isNotSelected(selectedSectionName, "-- Select a Section --")) {
            JOptionPane.showMessageDialog(this, "Please select a section first...", "No Section Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int sectionId = getSectionIdByName(selectedSectionName);
        if (sectionId == -1) return;

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Select Student Excel File");
        fileChooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Excel Workbook", "xlsx"));

        if (fileChooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        
        File file = fileChooser.getSelectedFile();
        setControlsEnabled(false);

        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() throws Exception {
                int importedCount = 0;
                int failedCount = 0;
                Connection conn = null;
                String sqlUser = "INSERT INTO users (username, password, user_type, security_question, security_answer) VALUES (?, ?, 'Student', ?, ?)";
                String sqlStudent = "INSERT INTO students (user_id, full_name, roll_number, section_id) VALUES (?, ?, ?, ?)";

                try (FileInputStream fis = new FileInputStream(file);
                     Workbook workbook = new XSSFWorkbook(fis)) {
                    
                    Sheet sheet = workbook.getSheetAt(0);
                    conn = DatabaseConnector.getConnection();
                    conn.setAutoCommit(false); 

                    try (PreparedStatement stmtUser = conn.prepareStatement(sqlUser, Statement.RETURN_GENERATED_KEYS);
                         PreparedStatement stmtStudent = conn.prepareStatement(sqlStudent)) {

                        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                            Row row = sheet.getRow(i);
                            if (row == null) continue;
                            try {
                                String fullName = row.getCell(0).getStringCellValue();
                                String rollNumber = row.getCell(1).getStringCellValue();
                                String username = row.getCell(2).getStringCellValue();
                                String password = row.getCell(3).getStringCellValue();
                                // Add default security Q/A
                                String defaultQuestion = "What city were you born in?";
                                String defaultAnswer = "city"; // User should change this later

                                stmtUser.setString(1, username);
                                stmtUser.setString(2, password);
                                stmtUser.setString(3, defaultQuestion);
                                stmtUser.setString(4, defaultAnswer);
                                stmtUser.executeUpdate();

                                int newUserId;
                                try (ResultSet generatedKeys = stmtUser.getGeneratedKeys()) {
                                    if (generatedKeys.next()) {
                                        newUserId = generatedKeys.getInt(1);
                                    } else {
                                        throw new SQLException("Failed to create user, no ID obtained.");
                                    }
                                }

                                stmtStudent.setInt(1, newUserId);
                                stmtStudent.setString(2, fullName);
                                stmtStudent.setString(3, rollNumber);
                                stmtStudent.setInt(4, sectionId);
                                stmtStudent.executeUpdate();
                                importedCount++;
                            } catch (Exception e) {
                                failedCount++;
                                System.err.println("Failed to import row " + i + ": " + e.getMessage());
                            }
                        }
                    }
                    conn.commit(); 
                } catch (Exception ex) {
                    if (conn != null) conn.rollback();
                    throw ex; // Re-throw to be caught by 'done()'
                } finally {
                    if (conn != null) {
                        conn.setAutoCommit(true);
                        conn.close();
                    }
                }
                return "Import Complete!\n\nSuccessfully Imported: " + importedCount + "\nFailed to Import: " + failedCount;
            }

            @Override
            protected void done() {
                try {
                    String resultMessage = get();
                    JOptionPane.showMessageDialog(StudentManagementPanel.this, resultMessage, "Import Result", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(StudentManagementPanel.this, "Error during bulk import: " + ex.getMessage(), "Import Failed", JOptionPane.ERROR_MESSAGE);
                } finally {
                    setControlsEnabled(true);
                    loadStudents(); // Refresh
                }
            }
        };
        worker.execute();
    }

    private boolean isNotSelected(String item, String prompt) {
        return item == null || item.equals(prompt);
    }
}