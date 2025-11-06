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
        
        topPanel.add(addButton);
        topPanel.add(editButton);
        topPanel.add(deleteButton);

        add(topPanel, BorderLayout.NORTH);

        // --- 2. Center Panel (Student Table) ---
        // Column names for the table
        String[] columnNames = {"Student ID", "Full Name", "Roll Number"};
        
        // Create a non-editable table model
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // Make table cells non-editable
            }
        };
        
        studentTable = new JTable(tableModel);
        studentTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); // Only one row selectable
        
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

        // (We will add logic for these buttons in the next step)
        addButton.addActionListener(e -> handleAddStudent());
        editButton.addActionListener(e -> handleEditStudent());
        deleteButton.addActionListener(e -> handleDeleteStudent());
    }

    /**
     * Loads the list of sections from the database into the JComboBox.
     */
    private void loadSections() {
        String sql = "SELECT section_name FROM sections ORDER BY section_name";

        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            // Clear existing items
            sectionComboBox.removeAllItems();
            sectionComboBox.addItem("-- Select a Section --"); // Add a prompt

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
        // Clear existing table data
        tableModel.setRowCount(0);

        String selectedSection = (String) sectionComboBox.getSelectedItem();
        
        // Don't load anything if the prompt is selected
        if (selectedSection == null || selectedSection.equals("-- Select a Section --")) {
            return;
        }

        // This query JOINS students and sections to find the right students
        String sql = "SELECT s.student_id, s.full_name, s.roll_number " +
                     "FROM students s " +
                     "JOIN sections sec ON s.section_id = sec.section_id " +
                     "WHERE sec.section_name = ?";

        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, selectedSection);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    // Add data as a row to the table model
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
    
    // --- Button Handlers (Placeholders for now) ---

    private void handleAddStudent() {
        String selectedSectionName = (String) sectionComboBox.getSelectedItem();

        // 1. Check if a section is selected
        if (selectedSectionName == null || selectedSectionName.equals("-- Select a Section --")) {
            JOptionPane.showMessageDialog(this, "Please select a section first.",
                    "No Section Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // 2. Get the ID for the selected section name
        int sectionId = getSectionIdByName(selectedSectionName);
        if (sectionId == -1) {
            JOptionPane.showMessageDialog(this, "Could not find section ID.",
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // 3. Find the parent Frame (the TeacherDashboard) to "own" the dialog
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        
        // 4. Create and show the dialog
        AddStudentDialog dialog = new AddStudentDialog(owner, sectionId);
        dialog.setVisible(true); // This call blocks until the dialog is closed

        // 5. After the dialog is closed, check if it was successful and refresh
        if (dialog.isSavedSuccessfully()) {
            loadStudents(); // Refresh the table
        }
    }

    private void handleEditStudent() {
        // 1. Check if a row is selected
        int selectedRow = studentTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select a student to edit.",
                    "No Student Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // 2. Get the student ID from the selected row (it's in the first column)
        int studentId = (int) tableModel.getValueAt(selectedRow, 0);

        // 3. Find the parent Frame (the TeacherDashboard)
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);

        // 4. Create and show the edit dialog
        EditStudentDialog dialog = new EditStudentDialog(owner, studentId);
        dialog.setVisible(true); // Blocks until dialog is closed

        // 5. After the dialog is closed, refresh the table if changes were saved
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
        
        // Ask for confirmation
        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to delete " + studentName + "?\n" +
                "This will also delete their login and attendance records.",
                "Confirm Deletion", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        
        if (confirm == JOptionPane.YES_OPTION) {
            // Delete the user from the 'users' table.
            // The 'ON DELETE CASCADE' in our 'students' table definition
            // means the 'students' record will be deleted automatically.
            // We first need to get the user_id from the student_id.
            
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
}