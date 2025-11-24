package com.zto.titansideaplugin.ui;

import com.zto.titansideaplugin.model.FieldInfo;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.util.List;

/**
 * 字段编辑表格
 */
public class FieldEditorTable extends JTable {
    
    private FieldTableModel model;
    private List<FieldInfo> fields;
    
    public FieldEditorTable(List<FieldInfo> fields) {
        this.fields = fields;
        this.model = new FieldTableModel(fields);
        setModel(model);
        
        // 设置列宽
        setColumnWidths();
        
        // 设置可编辑列
        setDefaultEditor(String.class, new DefaultCellEditor(new JTextField()));
        
        // 设置行高
        setRowHeight(25);
        
        // 设置表格选择模式
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    }
    
    /**
     * 获取更新后的字段列表
     */
    public List<FieldInfo> getFields() {
        return fields;
    }
    
    /**
     * 更新字段列表
     */
    public void updateFields(List<FieldInfo> newFields) {
        this.fields = newFields;
        this.model = new FieldTableModel(newFields);
        setModel(model);
        // 重新设置列宽（因为 setModel 会重置列模型）
        setColumnWidths();
    }
    
    /**
     * 设置列宽
     * 
     * setPreferredWidth vs setWidth 的区别：
     * - setPreferredWidth(int width): 设置列的"首选宽度"，这是建议的宽度，表格会根据可用空间自动调整
     * - setWidth(int width): 设置列的"实际宽度"，这是当前显示的宽度，会立即生效，但可能被用户调整或表格自动调整覆盖
     * 
     * 对于序号列，我们使用 setPreferredWidth 和 setMinWidth 来限制最小宽度，确保不会太窄
     */
    private void setColumnWidths() {
        if (getColumnModel().getColumnCount() >= 5) {
            // 序号列：设置首选宽度和最小宽度，确保能容纳百位数字
            javax.swing.table.TableColumn column0 = getColumnModel().getColumn(0);
            column0.setPreferredWidth(40);  // 首选宽度
            column0.setMinWidth(20);        // 最小宽度，防止被压缩得太窄
            column0.setMaxWidth(60);        // 最大宽度，防止被拉得太宽
            
            getColumnModel().getColumn(1).setPreferredWidth(120); // Column Name
            getColumnModel().getColumn(2).setPreferredWidth(100); // JDBC Type
            getColumnModel().getColumn(3).setPreferredWidth(120); // Java Type
            getColumnModel().getColumn(4).setPreferredWidth(120); // Property Name
        }
    }
    
    /**
     * 表格模型
     */
    private class FieldTableModel extends AbstractTableModel {
        private final String[] columnNames = {"序号", "Column Name", "JDBC Type", "Java Type", "Property Name"};
        private List<FieldInfo> data;
        
        public FieldTableModel(List<FieldInfo> data) {
            this.data = data;
        }
        
        @Override
        public int getRowCount() {
            return data.size();
        }
        
        @Override
        public int getColumnCount() {
            return columnNames.length;
        }
        
        @Override
        public String getColumnName(int column) {
            return columnNames[column];
        }
        
        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            FieldInfo field = data.get(rowIndex);
            switch (columnIndex) {
                case 0:
                    return rowIndex + 1; // 序号从1开始
                case 1:
                    return field.getColumnName();
                case 2:
                    return field.getJdbcType();
                case 3:
                    return field.getJavaType();
                case 4:
                    return field.getPropertyName();
                default:
                    return null;
            }
        }
        
        @Override
        public boolean isCellEditable(int rowIndex, int columnIndex) {
            // 序号、Column Name 和 JDBC Type 不可编辑，Java Type 和 Property Name 可编辑
            return columnIndex == 3 || columnIndex == 4;
        }
        
        @Override
        public void setValueAt(Object aValue, int rowIndex, int columnIndex) {
            FieldInfo field = data.get(rowIndex);
            String value = aValue != null ? aValue.toString() : "";
            
            if (columnIndex == 3) {
                // 更新 Java Type
                field.setJavaType(value);
            } else if (columnIndex == 4) {
                // 更新 Property Name
                field.setPropertyName(value);
            }
            
            fireTableCellUpdated(rowIndex, columnIndex);
        }
        
        @Override
        public Class<?> getColumnClass(int columnIndex) {
            if (columnIndex == 0) {
                return Integer.class; // 序号列显示为整数
            }
            return String.class;
        }
    }
}

