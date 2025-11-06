import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Vector;

public class TimetableManagementPanel extends JPanel {

    // GUI Components
    private JComboBox<SectionItem> sectionComboBox;
    private JComboBox<SubjectItem> subjectComboBox;
    private JComboBox<String> dayComboBox;
    private JTextField startTimeField; // Using JTextField for "HH:MM" format
    private JTextField endTimeField;
    private JButton addButton;
    private JButton deleteButton;

    private JTable timetableTable;
    private DefaultTableModel tableModel;

    public TimetableManagementPanel() {
        setLayout(new BorderLayout(10, 10));

        // --- 1. Top Panel (Add New Entry Form) ---
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createTitledBorder("Add Timetable Entry"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Row 0: Section
        gbc.gridx = 0; gbc.gridy = 0;
        formPanel.add(new JLabel("Section:"), gbc);
        gbc.gridx = 1;
        sectionComboBox = new JComboBox<>();
        formPanel.add(sectionComboBox, gbc);

        // Row 0: Subject
        gbc.gridx = 2; gbc.gridy = 0;
        formPanel.add(new JLabel("Subject:"), gbc);
        gbc.gridx = 3;
        subjectComboBox = new JComboBox<>();
        formPanel.add(subjectComboBox, gbc);

        // Row 1: Day
        gbc.gridx = 0; gbc.gridy = 1;
        formPanel.add(new JLabel("Day:"), gbc);
        gbc.gridx = 1;
        String[] days = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        dayComboBox = new JComboBox<>(days);
        formPanel.add(dayComboBox, gbc);

        // Row 1: Start Time
        gbc.gridx = 2; gbc.gridy = 1;
        formPanel.add(new JLabel("Start Time (HH:MM):"), gbc);
        gbc.gridx = 3;
        startTimeField = new JTextField("09:00");
        formPanel.add(startTimeField, gbc);

        // Row 1: End Time
        gbc.gridx = 4; gbc.gridy = 1;
        formPanel.add(new JLabel("End Time (HH:MM):"), gbc);
        gbc.gridx = 5;
        endTimeField = new JTextField("10:00");
        formPanel.add(endTimeField, gbc);

        // Row 2: Add Button
        gbc.gridx = 5; gbc.gridy = 2;
        gbc.anchor = GridBagConstraints.EAST;
        addButton = new JButton("Add Entry");
        formPanel.add(addButton, gbc);

        add(formPanel, BorderLayout.NORTH);

        // --- 2. Center Panel (Current Timetable) ---
        String[] columnNames = {"ID", "Day", "Start Time", "End Time", "Subject"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        timetableTable = new JTable(tableModel);
        // Hide the ID column (it's for delete logic)
        timetableTable.removeColumn(timetableTable.getColumnModel().getColumn(0));
        
        JScrollPane scrollPane = new JScrollPane(timetableTable);
        add(scrollPane, BorderLayout.CENTER);
        
        // --- 3. Bottom Panel (Delete Button) ---
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        deleteButton = new JButton("Delete Selected Entry");
        bottomPanel.add(deleteButton);
        add(bottomPanel, BorderLayout.SOUTH);

        // --- 4. Listeners and Data Loading ---
        loadSections();
        
        sectionComboBox.addActionListener(e -> {
            loadSubjects();
            loadTimetable();
        });
        
        addButton.addActionListener(e -> addEntry());
        deleteButton.addActionListener(e -> deleteEntry());
    }

    private void loadSections() {
        String sql = "SELECT section_id, section_name FROM sections ORDER BY section_name";
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            
            sectionComboBox.removeAllItems();
            while (rs.next()) {
                sectionComboBox.addItem(new SectionItem(
                        rs.getInt("section_id"),
                        rs.getString("section_name")
                ));
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void loadSubjects() {
        SectionItem selectedSection = (SectionItem) sectionComboBox.getSelectedItem();
        if (selectedSection == null) return;

        subjectComboBox.removeAllItems();
        String sql = "SELECT sub.subject_id, sub.subject_name " +
                     "FROM subjects sub " +
                     "JOIN section_subjects ss ON sub.subject_id = ss.subject_id " +
                     "WHERE ss.section_id = ?";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, selectedSection.id);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    subjectComboBox.addItem(new SubjectItem(
                            rs.getInt("subject_id"),
                            rs.getString("subject_name")
                    ));
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }
    
    private void loadTimetable() {
        tableModel.setRowCount(0); // Clear table
        SectionItem selectedSection = (SectionItem) sectionComboBox.getSelectedItem();
        if (selectedSection == null) return;
        
        String sql = "SELECT tt.timetable_id, tt.day_of_week, " +
                     "       TIME_FORMAT(tt.start_time, '%H:%i') as start_time, " +
                     "       TIME_FORMAT(tt.end_time, '%H:%i') as end_time, " +
                     "       sub.subject_name " +
                     "FROM timetable tt " +
                     "JOIN subjects sub ON tt.subject_id = sub.subject_id " +
                     "WHERE tt.section_id = ? " +
                     "ORDER BY FIELD(tt.day_of_week, 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'), tt.start_time";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, selectedSection.id);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Vector<Object> row = new Vector<>();
                    row.add(rs.getInt("timetable_id")); // Hidden ID
                    row.add(rs.getString("day_of_week"));
                    row.add(rs.getString("start_time"));
                    row.add(rs.getString("end_time"));
                    row.add(rs.getString("subject_name"));
                    tableModel.addRow(row);
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }
    }

    private void addEntry() {
        // 1. Get all data
        SectionItem section = (SectionItem) sectionComboBox.getSelectedItem();
        SubjectItem subject = (SubjectItem) subjectComboBox.getSelectedItem();
        String day = (String) dayComboBox.getSelectedItem();
        String startTime = startTimeField.getText();
        String endTime = endTimeField.getText();
        
        // 2. Validation
        if (section == null || subject == null || startTime.isEmpty() || endTime.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please fill all fields.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        // Basic time validation
        if (!startTime.matches("\\d{2}:\\d{2}") || !endTime.matches("\\d{2}:\\d{2}")) {
            JOptionPane.showMessageDialog(this, "Time must be in HH:MM format (e.g., 09:30).", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // 3. Database Insert
        String sql = "INSERT INTO timetable (section_id, subject_id, day_of_week, start_time, end_time) VALUES (?, ?, ?, ?, ?)";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, section.id);
            stmt.setInt(2, subject.id);
            stmt.setString(3, day);
            stmt.setString(4, startTime);
            stmt.setString(5, endTime);
            
            stmt.executeUpdate();
            JOptionPane.showMessageDialog(this, "Timetable entry added!");
            loadTimetable(); // Refresh the table
            
        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }
    
    private void deleteEntry() {
        int selectedRow = timetableTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select an entry to delete.", "Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        // Get the hidden ID from the model (it's at index 0)
        int timetableId = (int) tableModel.getValueAt(selectedRow, 0);
        
        int confirm = JOptionPane.showConfirmDialog(this, "Are you sure you want to delete this entry?", 
                "Confirm Deletion", JOptionPane.YES_NO_OPTION);
        
        if (confirm != JOptionPane.YES_OPTION) return;
        
        String sql = "DELETE FROM timetable WHERE timetable_id = ?";
        
        try (Connection conn = DatabaseConnector.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            
            stmt.setInt(1, timetableId);
            stmt.executeUpdate();
            JOptionPane.showMessageDialog(this, "Entry deleted!");
            loadTimetable(); // Refresh the table
            
        } catch (SQLException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // --- Helper classes for ComboBoxes ---
    private static class SectionItem {
        int id; String name;
        SectionItem(int id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }
    
    private static class SubjectItem {
        int id; String name;
        SubjectItem(int id, String name) { this.id = id; this.name = name; }
        @Override public String toString() { return name; }
    }
}