package com.zto.titansideaplugin.model;

/**
 * 字段信息
 */
public class FieldInfo {
    private String columnName;
    private String propertyName;
    private String javaType;
    private String jdbcType;
    private boolean nullable = true;
    private String comment = "";
    private boolean isPrimaryKey = false;
    private boolean isAutoIncrement = false;
    private String defaultValue;

    public FieldInfo() {
    }

    public FieldInfo(String columnName, String propertyName, String javaType, String jdbcType,
                     boolean nullable, String comment, boolean isPrimaryKey, 
                     boolean isAutoIncrement, String defaultValue) {
        this.columnName = columnName;
        this.propertyName = propertyName;
        this.javaType = javaType;
        this.jdbcType = jdbcType;
        this.nullable = nullable;
        this.comment = comment != null ? comment : "";
        this.isPrimaryKey = isPrimaryKey;
        this.isAutoIncrement = isAutoIncrement;
        this.defaultValue = defaultValue;
    }

    // Getters and Setters
    public String getColumnName() {
        return columnName;
    }

    public void setColumnName(String columnName) {
        this.columnName = columnName;
    }

    public String getPropertyName() {
        return propertyName;
    }

    public void setPropertyName(String propertyName) {
        this.propertyName = propertyName;
    }

    public String getJavaType() {
        return javaType;
    }

    public void setJavaType(String javaType) {
        this.javaType = javaType;
    }

    public String getJdbcType() {
        return jdbcType;
    }

    public void setJdbcType(String jdbcType) {
        this.jdbcType = jdbcType;
    }

    public boolean isNullable() {
        return nullable;
    }

    public void setNullable(boolean nullable) {
        this.nullable = nullable;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public boolean isPrimaryKey() {
        return isPrimaryKey;
    }

    public void setPrimaryKey(boolean primaryKey) {
        isPrimaryKey = primaryKey;
    }

    public boolean isAutoIncrement() {
        return isAutoIncrement;
    }

    public void setAutoIncrement(boolean autoIncrement) {
        isAutoIncrement = autoIncrement;
    }

    public String getDefaultValue() {
        return defaultValue;
    }

    public void setDefaultValue(String defaultValue) {
        this.defaultValue = defaultValue;
    }
}

