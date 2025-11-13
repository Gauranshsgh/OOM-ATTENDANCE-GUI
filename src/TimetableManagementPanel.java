import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Vector;

public class TimetableManagementPanel extends JPanel {

    private JComboBox<SectionItem> sectionComboBox;
    private JComboBox<SubjectItem> subjectComboBox;
    private JComboBox<String> dayComboBox;
    private JTextField startTimeField;
    private JTextField endTimeField;
    private JButton addButton, deleteButton;
    private JTable timetableTable;
    private DefaultTableModel tableModel;
    private JPanel formPanel; // Panel to disable

    // Helper classes
    private static class SectionItem { int id; String name; SectionItem(int id, String name) { this.id = id; this.name = name; } @Override public String toString() { return name; } }
    private static class SubjectItem { int id; String name; SubjectItem(int id, String name) { this.id = id; this.name = name; } @Override public String toString() { return name; } }

    public TimetableManagementPanel() {
        setLayout(new BorderLayout(10, 10));

        formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createTitledBorder("Add Timetable Entry"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5); gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0; formPanel.add(new JLabel("Section:"), gbc);
        gbc.gridx = 1; sectionComboBox = new JComboBox<>(); formPanel.add(sectionComboBox, gbc);
        gbc.gridx = 2; gbc.gridy = 0; formPanel.add(new JLabel("Subject:"), gbc);
        gbc.gridx = 3; subjectComboBox = new JComboBox<>(); formPanel.add(subjectComboBox, gbc);
        gbc.gridx = 0; gbc.gridy = 1; formPanel.add(new JLabel("Day:"), gbc);
        gbc.gridx = 1; String[] days = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        dayComboBox = new JComboBox<>(days); formPanel.add(dayComboBox, gbc);
        gbc.gridx = 2; gbc.gridy = 1; formPanel.add(new JLabel("Start Time (HH:MM):"), gbc);
        gbc.gridx = 3; startTimeField = new JTextField("09:00"); formPanel.add(startTimeField, gbc);
        gbc.gridx = 4; gbc.gridy = 1; formPanel.add(new JLabel("End Time (HH:MM):"), gbc);
        gbc.gridx = 5; endTimeField = new JTextField("10:00"); formPanel.add(endTimeField, gbc);
        gbc.gridx = 5; gbc.gridy = 2; gbc.anchor = GridBagConstraints.EAST;
        addButton = new JButton("Add Entry"); formPanel.add(addButton, gbc);
        add(formPanel, BorderLayout.NORTH);

        String[] columnNames = {"ID", "Day", "Start Time", "End Time", "Subject"};
        tableModel = new DefaultTableModel(columnNames, 0) { @Override public boolean isCellEditable(int r, int c) { return false; } };
        timetableTable = new JTable(tableModel);
        timetableTable.removeColumn(timetableTable.getColumnModel().getColumn(0)); // Hide ID
        add(new JScrollPane(timetableTable), BorderLayout.CENTER);
        
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        deleteButton = new JButton("Delete Selected Entry");
        bottomPanel.add(deleteButton);
        add(bottomPanel, BorderLayout.SOUTH);

        loadSections(); // Now a SwingWorker
        sectionComboBox.addActionListener(e -> { loadSubjects(); loadTimetable(); });
        addButton.addActionListener(e -> addEntry()); // Now a SwingWorker
        deleteButton.addActionListener(e -> deleteEntry()); // Now a SwingWorker
    }

    private void setControlsEnabled(boolean enabled) {
        for(Component c : formPanel.getComponents()) c.setEnabled(enabled);
        deleteButton.setEnabled(enabled);
        timetableTable.setEnabled(enabled);
        setCursor(enabled ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    }

    private void loadSections() {
        setControlsEnabled(false);
        SwingWorker<Vector<SectionItem>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<SectionItem> doInBackground() throws Exception {
                Vector<SectionItem> items = new Vector<>();
                String sql = "SELECT section_id, section_name FROM sections ORDER BY section_name";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql);
                     ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        items.add(new SectionItem(rs.getInt("section_id"), rs.getString("section_name")));
                    }
                }
                return items;
            }
            @Override
            protected void done() {
                try {
                    sectionComboBox.removeAllItems();
                    Vector<SectionItem> items = get();
                    for(SectionItem item : items) sectionComboBox.addItem(item);
                } catch (Exception ex) { ex.printStackTrace(); } 
                finally { setControlsEnabled(true); }
            }
        };
        worker.execute();
    }

    private void loadSubjects() {
        SectionItem selectedSection = (SectionItem) sectionComboBox.getSelectedItem();
        if (selectedSection == null) return;
        setControlsEnabled(false);

        SwingWorker<Vector<SubjectItem>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<SubjectItem> doInBackground() throws Exception {
                Vector<SubjectItem> items = new Vector<>();
                String sql = "SELECT sub.subject_id, sub.subject_name " +
                             "FROM subjects sub " +
                             "JOIN section_subjects ss ON sub.subject_id = ss.subject_id " +
                             "WHERE ss.section_id = ?";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, selectedSection.id);
                    try (ResultSet rs = stmt.executeQuery()) {
                        while (rs.next()) {
                            items.add(new SubjectItem(rs.getInt("subject_id"), rs.getString("subject_name")));
                        }
                    }
                }
                return items;
            }
            @Override
            protected void done() {
                try {
                    subjectComboBox.removeAllItems();
                    Vector<SubjectItem> items = get();
                    for(SubjectItem item : items) subjectComboBox.addItem(item);
                } catch (Exception ex) { ex.printStackTrace(); } 
                finally { setControlsEnabled(true); }
            }
        };
        worker.execute();
    }
    
    private void loadTimetable() {
        SectionItem selectedSection = (SectionItem) sectionComboBox.getSelectedItem();
        if (selectedSection == null) return;
        setControlsEnabled(false);
        tableModel.setRowCount(0);
        
        SwingWorker<Vector<Vector<Object>>, Void> worker = new SwingWorker<>() {
            @Override
            protected Vector<Vector<Object>> doInBackground() throws Exception {
                Vector<Vector<Object>> rows = new Vector<>();
                String sql = "SELECT tt.timetable_id, tt.day_of_week, " +
                             "TIME_FORMAT(tt.start_time, '%H:%i') as start_time, " +
                             "TIME_FORMAT(tt.end_time, '%H:%i') as end_time, " +
                             "sub.subject_name " +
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
                            row.add(rs.getInt("timetable_id"));
                            row.add(rs.getString("day_of_week"));
                            row.add(rs.getString("start_time"));
                            row.add(rs.getString("end_time"));
                            row.add(rs.getString("subject_name"));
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
                    for(Vector<Object> row : rows) tableModel.addRow(row);
                } catch (Exception ex) { ex.printStackTrace(); } 
                finally { setControlsEnabled(true); }
            }
        };
        worker.execute();
    }

    private void addEntry() {
        SectionItem section = (SectionItem) sectionComboBox.getSelectedItem();
        SubjectItem subject = (SubjectItem) subjectComboBox.getSelectedItem();
        String day = (String) dayComboBox.getSelectedItem();
        String startTime = startTimeField.getText();
        String endTime = endTimeField.getText();
        
        if (section == null || subject == null || startTime.isEmpty() || endTime.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please fill all fields.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (!startTime.matches("\\d{2}:\\d{2}") || !endTime.matches("\\d{2}:\\d{2}")) {
            JOptionPane.showMessageDialog(this, "Time must be in HH:MM format (e.g., 09:30).", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        setControlsEnabled(false);

        SwingWorker<Boolean, Void> worker = new SwingWorker<>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                String sql = "INSERT INTO timetable (section_id, subject_id, day_of_week, start_time, end_time) VALUES (?, ?, ?, ?, ?)";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, section.id);
                    stmt.setInt(2, subject.id);
                    stmt.setString(3, day);
                    stmt.setString(4, startTime);
                    stmt.setString(5, endTime);
                    stmt.executeUpdate();
                    return true;
                }
            }
            @Override
            protected void done() {
                try {
                    boolean success = get();
                    if(success) {
                        JOptionPane.showMessageDialog(TimetableManagementPanel.this, "Timetable entry added!");
                        loadTimetable(); // Refresh
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(TimetableManagementPanel.this, "Error: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
                }
                // loadTimetable will re-enable controls
            }
        };
        worker.execute();
    }
    
    private void deleteEntry() {
        int selectedRow = timetableTable.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select an entry to delete.", "Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int timetableId = (int) tableModel.getValueAt(selectedRow, 0);
        int confirm = JOptionPane.showConfirmDialog(this, "Are you sure you want to delete this entry?", "Confirm Deletion", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;
        
        setControlsEnabled(false);

        SwingWorker<Boolean, Void> worker = new SwingWorker<>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                String sql = "DELETE FROM timetable WHERE timetable_id = ?";
                try (Connection conn = DatabaseConnector.getConnection();
                     PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, timetableId);
                    stmt.executeUpdate();
                    return true;
                }
            }
            @Override
            protected void done() {
                try {
                    boolean success = get();
                    if(success) {
                        JOptionPane.showMessageDialog(TimetableManagementPanel.this, "Entry deleted!");
                        loadTimetable(); // Refresh
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                    JOptionPane.showMessageDialog(TimetableManagementPanel.this, "Error: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
                }
                // loadTimetable will re-enable controls
            }
        };
        worker.execute();
    }
}