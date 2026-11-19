package com.lendloop.view.components;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Read-only table model backed by a list of objects and one getter per column. */
public class ListTableModel<T> extends AbstractTableModel {

    private final List<String> columns = new ArrayList<>();
    private final List<Function<T, Object>> getters = new ArrayList<>();
    private List<T> rows = new ArrayList<>();

    public ListTableModel<T> column(String name, Function<T, Object> getter) {
        columns.add(name);
        getters.add(getter);
        // Lets a JTable that already uses this model create the new column
        fireTableStructureChanged();
        return this;
    }

    public void setRows(List<T> rows) {
        this.rows = new ArrayList<>(rows);
        fireTableDataChanged();
    }

    public T getRow(int index) {
        return index < 0 || index >= rows.size() ? null : rows.get(index);
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return columns.size();
    }

    @Override
    public String getColumnName(int column) {
        return columns.get(column);
    }

    @Override
    public Object getValueAt(int row, int column) {
        return getters.get(column).apply(rows.get(row));
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        return false;
    }
}
