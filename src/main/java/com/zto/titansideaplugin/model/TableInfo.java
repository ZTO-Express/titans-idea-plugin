package com.zto.titansideaplugin.model;

import java.util.List;

/**
 * 表信息
 */
public class TableInfo {
    private String tableName;
    private String className;
    private List<FieldInfo> fields;
    private List<String> primaryKeys;
    private String comment;

    public TableInfo() {
        this.primaryKeys = new java.util.ArrayList<>();
        this.comment = "";
    }

    public TableInfo(String tableName, String className, List<FieldInfo> fields, 
                     List<String> primaryKeys, String comment) {
        this.tableName = tableName;
        this.className = className;
        this.fields = fields;
        this.primaryKeys = primaryKeys != null ? primaryKeys : new java.util.ArrayList<>();
        this.comment = comment != null ? comment : "";
    }

    // Getters and Setters
    public String getTableName() {
        return tableName;
    }

    public void setTableName(String tableName) {
        this.tableName = tableName;
    }

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public List<FieldInfo> getFields() {
        return fields;
    }

    public void setFields(List<FieldInfo> fields) {
        this.fields = fields;
    }

    public List<String> getPrimaryKeys() {
        return primaryKeys;
    }

    public void setPrimaryKeys(List<String> primaryKeys) {
        this.primaryKeys = primaryKeys;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }
}

