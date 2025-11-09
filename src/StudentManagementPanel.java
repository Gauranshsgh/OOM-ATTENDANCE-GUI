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

// --- IMPORTS ADDED FOR BULK UPLOAD ---
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.File;
import java.io.FileInputStream;
import javax.swing.JFileChooser;
import java.sql.Statement;
// --- END OF NEW IMPORTS ---

public class StudentManagementPanel extends JPanel {

    // GUI Components
    private JComboBox<String> sectionComboBox;
    private JTable studentTable;
    private DefaultTableModel tableModel;
    private JButton addButton, editButton, deleteButton;

    public StudentManagementPanel() {
        setLayout(new BorderLayout(10, 10)); // Layout with 10px h/v gaps

        // --- 1. Top Panel (Controls) ---
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        topPanel.add(new JLabel("Select Section:"));

        sectionComboBox = new JComboBox<>();
        topPanel.add(sectionComboBox);
        
        addButton = new JButton("Add Student");
        editButton = new JButton("Edit Selected");
        deleteButton = new JButton("Delete Selected");
        JButton importButton = new JButton("Import from Excel"); // This button is ready

        topPanel.add(addButton);
        topPanel.add(editButton);
        topPanel.add(deleteButton);
        topPanel.add(importButton); // This button is ready

        add(topPanel, BorderLayout.NORTH);
        

        // --- 2. Center Panel (Student Table) ---
        String[] columnNames = {"Student ID", "Full Name", "Roll Number"};
        
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // Make table cells non-editable
            }
        };
        
        studentTable = new JTable(tableModel);
        studentTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); 
        
        JScrollPane scrollPane = new JScrollPane(studentTable);
        add(scrollPane, BorderLayout.CENTER);

        // --- 3. Load Initial Data ---
        loadSections();

        // --- 4. Add Action Listeners ---
        sectionComboBox.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                loadStudents(); // Load students when section changes
            }
        });

        addButton.addActionListener(e -> handleAddStudent());
        editButton.addActionListener(e -> handleEditStudent());
        deleteButton.addActionListener(e -> handleDeleteStudent());
        importButton.addActionListener(e -> handleBulkImport()); // This listener is ready
    }

    /**
     * Loads the list of sections from the database into the JComboBox.
     */
    private void loadSections() {
        String sql = "SELECT section_name FROM sections ORDER BY section_name";

        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            sectionComboBox.removeAllItems();
            sectionComboBox.addItem("-- Select a Section --"); 

            while (rs.next()) {
                sectionComboBox.addItem(rs.getString("section_name"));
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error loading sections: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Helper method to get the section_id from the database
     * using the section_name.
     */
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
        return -1; // Not found
    }

    /**
     * Loads students from the database into the JTable based on the
     * currently selected section in the JComboBox.
     */
    private void loadStudents() {
        tableModel.setRowCount(0);

        String selectedSection = (String) sectionComboBox.getSelectedItem();
        
        if (isNotSelected(selectedSection, "-- Select a Section --")) {
            return;
        }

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
                    tableModel.addRow(row);
                }
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error loading students: " + ex.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }
    
    // --- Button Handlers ---

    private void handleAddStudent() {
        String selectedSectionName = (String) sectionComboBox.getSelectedItem();

        if (isNotSelected(selectedSectionName, "-- Select a Section --")) {
            JOptionPane.showMessageDialog(this, "Please select a section first.",
                    "No Section Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int sectionId = getSectionIdByName(selectedSectionName);
        if (sectionId == -1) {
            JOptionPane.showMessageDialog(this, "Could not find section ID.",
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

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
            JOptionPane.showMessageDialog(this, "Please select a student to edit.",
                    "No Student Selected", JOptionPane.WARNING_MESSAGE);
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
            JOptionPane.showMessageDialog(this, "Please select a student to delete.", 
                    "No Student Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int studentId = (int) tableModel.getValueAt(selectedRow, 0);
        String studentName = (String) tableModel.getValueAt(selectedRow, 1);
        
        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to delete " + studentName + "?\n" +
                "This will also delete their login and attendance records.",
                "Confirm Deletion", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        
        if (confirm == JOptionPane.YES_OPTION) {
            String sql = "DELETE FROM users WHERE user_id = (SELECT user_id FROM students WHERE student_id = ?)";
            
            try (Connection conn = DatabaseConnector.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                
                stmt.setInt(1, studentId);
                int rowsAffected = stmt.executeUpdate();
                
                if (rowsAffected > 0) {
                    JOptionPane.showMessageDialog(this, "Student deleted successfully.");
                    loadStudents(); // Refresh the table
                } else {
                    JOptionPane.showMessageDialog(this, "Error: Student not found.", 
                            "Deletion Error", JOptionPane.ERROR_MESSAGE);
                }
                
            } catch (SQLException ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(this, "Error deleting student: " + ex.getMessage(),
                        "Database Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
    
    // --- NEW METHODS FOR BULK UPLOAD ---

    /**
     * Handles the "Import from Excel" button click.
     * Asks the user for a file and then starts the import process.
     */
    private void handleBulkImport() {
        String selectedSectionName = (String) sectionComboBox.getSelectedItem();

        // 1. Check if a section is selected
        if (isNotSelected(selectedSectionName, "-- Select a Section --")) {
            JOptionPane.showMessageDialog(this, "Please select a section first to import students into.",
                    "No Section Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // 2. Get the Section ID
        int sectionId = getSectionIdByName(selectedSectionName);
        if (sectionId == -1) {
            JOptionPane.showMessageDialog(this, "Could not find selected section ID.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // 3. Show File Chooser
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Select Student Excel File");
        fileChooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Excel Workbook", "xlsx"));

        if (fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            importStudentsFromFile(file, sectionId);
        }
    }

    /**
     * Reads the Excel file and inserts students into the database in a single transaction.
     * Expected Excel format:
     * Column A: Full Name
     * Column B: Roll Number
     * Column C: Username (for login)
     * Column D: Password (for login)
     */
    private void importStudentsFromFile(File file, int sectionId) {
        Connection conn = null;
        int importedCount = 0;
        int failedCount = 0;

        String sqlUser = "INSERT INTO users (username, password, user_type) VALUES (?, ?, 'Student')";
        String sqlStudent = "INSERT INTO students (user_id, full_name, roll_number, section_id) VALUES (?, ?, ?, ?)";

        try (FileInputStream fis = new FileInputStream(file);
             Workbook workbook = new XSSFWorkbook(fis)) {
            
            Sheet sheet = workbook.getSheetAt(0); // Get the first sheet
            conn = DatabaseConnector.getConnection();
            conn.setAutoCommit(false); // Start transaction

            try (PreparedStatement stmtUser = conn.prepareStatement(sqlUser, Statement.RETURN_GENERATED_KEYS);
                 PreparedStatement stmtStudent = conn.prepareStatement(sqlStudent)) {

                // Loop through all rows (skip header row, index 0)
                for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                    Row row = sheet.getRow(i);
                    if (row == null) continue; // Skip empty rows

                    try {
                        // 1. Read data from Excel cells
                        String fullName = row.getCell(0).getStringCellValue();
                        String rollNumber = row.getCell(1).getStringCellValue();
                        String username = row.getCell(2).getStringCellValue();
                        String password = row.getCell(3).getStringCellValue();

                        // 2. Insert into 'users'
                        stmtUser.setString(1, username);
                        stmtUser.setString(2, password);
                        stmtUser.executeUpdate();

                        // 3. Get the new user_id
                        int newUserId;
                        try (ResultSet generatedKeys = stmtUser.getGeneratedKeys()) {
                            if (generatedKeys.next()) {
                                newUserId = generatedKeys.getInt(1);
                            } else {
                                throw new SQLException("Failed to create user, no ID obtained.");
                            }
                        }

                        // 4. Insert into 'students'
                        stmtStudent.setInt(1, newUserId);
                        stmtStudent.setString(2, fullName);
                        stmtStudent.setString(3, rollNumber);
                        stmtStudent.setInt(4, sectionId);
                        stmtStudent.executeUpdate();
                        
                        importedCount++;

                    } catch (Exception e) {
                        failedCount++;
                        System.err.println("Failed to import row " + i + ": " + e.getMessage());
                        // Continue to next row
                    }
                }
            }
            
            conn.commit(); // Commit the transaction
            JOptionPane.showMessageDialog(this,
                    "Import Complete!\n\nSuccessfully Imported: " + importedCount + "\nFailed to Import: " + failedCount,
                    "Import Result", JOptionPane.INFORMATION_MESSAGE);
            
            loadStudents(); // Refresh the table

        } catch (Exception ex) {
            try {
                if (conn != null) conn.rollback(); // Roll back on error
            } catch (SQLException e) {
                e.printStackTrace();
            }
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error during bulk import: " + ex.getMessage(),
                    "Import Failed", JOptionPane.ERROR_MESSAGE);
        } finally {
            try {
                if (conn != null) {
                    conn.setAutoCommit(true);
                    conn.close();
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    // --- NEW HELPER METHOD ---
    private boolean isNotSelected(String item, String prompt) {
        return item == null || item.equals(prompt);
    }
}