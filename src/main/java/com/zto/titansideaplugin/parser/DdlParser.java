package com.zto.titansideaplugin.parser;

import com.zto.titansideaplugin.model.DatabaseDialect;
import com.zto.titansideaplugin.model.FieldInfo;
import com.zto.titansideaplugin.model.TableInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DDL 解析器
 */
public class DdlParser {
    
    private DatabaseDialect dialect = DatabaseDialect.MYSQL;
    
    /**
     * 设置数据库方言
     */
    public void setDialect(DatabaseDialect dialect) {
        this.dialect = dialect != null ? dialect : DatabaseDialect.MYSQL;
    }
    
    /**
     * 解析 DDL 语句
     */
    public TableInfo parse(String ddl) {
        String normalizedDdl = normalizeDdl(ddl);
        if (normalizedDdl == null || normalizedDdl.trim().isEmpty()) {
            return null;
        }
        
        // 提取表名
        String tableName = extractTableName(normalizedDdl);
        if (tableName == null) {
            return null;
        }
        
        // 提取字段信息
        List<FieldInfo> fields = extractFields(normalizedDdl);
        
        // 提取主键
        List<String> primaryKeys = extractPrimaryKeys(normalizedDdl);
        
        // 提取表注释
        String comment = extractTableComment(normalizedDdl);
        
        // 标记主键字段
        List<FieldInfo> fieldsWithPrimaryKey = new ArrayList<>();
        for (FieldInfo field : fields) {
            FieldInfo newField = new FieldInfo(
                field.getColumnName(),
                field.getPropertyName(),
                field.getJavaType(),
                field.getJdbcType(),
                field.isNullable(),
                field.getComment(),
                primaryKeys.contains(field.getColumnName()),
                field.isAutoIncrement(),
                field.getDefaultValue()
            );
            fieldsWithPrimaryKey.add(newField);
        }
        
        // 生成类名
        String className = toCamelCase(tableName, true);
        
        return new TableInfo(tableName, className, fieldsWithPrimaryKey, primaryKeys, comment);
    }
    
    /**
     * 规范化 DDL 语句
     */
    private String normalizeDdl(String ddl) {
        if (ddl == null) {
            return "";
        }
        return ddl
            .replaceAll("--.*", "") // 移除单行注释
            .replaceAll("/\\*[\\s\\S]*?\\*/", "") // 移除多行注释
            .replace("\n", " ")
            .replace("\r", " ")
            .replaceAll("\\s+", " ")
            .trim();
    }
    
    /**
     * 提取表名
     */
    private String extractTableName(String ddl) {
        // 根据方言构建不同的正则表达式
        String quote = Pattern.quote(dialect.getIdentifierQuote());
        String patternStr;
        
        if (dialect == DatabaseDialect.SQLSERVER) {
            // SQL Server 使用 [表名]
            patternStr = "(?i)CREATE\\s+TABLE\\s+(?:\\[)?([a-zA-Z_][a-zA-Z0-9_]*)(?:\\])?";
        } else {
            // MySQL, PostgreSQL, Oracle 等
            patternStr = "(?i)CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?(?:"
                    + quote + ")?([a-zA-Z_][a-zA-Z0-9_]*)(?:" + quote + ")?";
        }
        
        Pattern pattern = Pattern.compile(patternStr, Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(ddl);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }
    
    /**
     * 提取字段信息
     */
    private List<FieldInfo> extractFields(String ddl) {
        List<FieldInfo> fields = new ArrayList<>();
        
        // 提取字段定义部分（在括号内）
        Pattern fieldPattern = Pattern.compile(
            "\\(([^)]+)\\)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
        );
        Matcher matcher = fieldPattern.matcher(ddl);
        
        if (matcher.find()) {
            String fieldDefinitions = matcher.group(1);
            
            // 分割字段定义（考虑括号嵌套）
            List<String> fieldDefs = splitFieldDefinitions(fieldDefinitions);
            
            for (String fieldDef : fieldDefs) {
                FieldInfo field = parseFieldDefinition(fieldDef.trim());
                if (field != null) {
                    fields.add(field);
                }
            }
        }
        
        return fields;
    }
    
    /**
     * 分割字段定义（处理括号嵌套）
     */
    private List<String> splitFieldDefinitions(String definitions) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        
        for (char c : definitions.toCharArray()) {
            switch (c) {
                case '(':
                    depth++;
                    current.append(c);
                    break;
                case ')':
                    depth--;
                    current.append(c);
                    break;
                case ',':
                    if (depth == 0) {
                        fields.add(current.toString());
                        current = new StringBuilder();
                    } else {
                        current.append(c);
                    }
                    break;
                default:
                    current.append(c);
                    break;
            }
        }
        
        if (current.length() > 0) {
            fields.add(current.toString());
        }
        
        return fields;
    }
    
    /**
     * 解析单个字段定义
     */
    private FieldInfo parseFieldDefinition(String fieldDef) {
        // 跳过约束定义（PRIMARY KEY, FOREIGN KEY 等）
        if (fieldDef.matches("(?i)^(PRIMARY\\s+KEY|FOREIGN\\s+KEY|UNIQUE|INDEX|KEY|CONSTRAINT).*")) {
            return null;
        }
        
        String[] parts = fieldDef.trim().split("\\s+");
        if (parts.length == 0) {
            return null;
        }
        
        // 提取列名（根据方言移除引号）
        String columnName = parts[0];
        String quote = dialect.getIdentifierQuote();
        if (dialect == DatabaseDialect.SQLSERVER) {
            columnName = columnName.replace("[", "").replace("]", "");
        } else {
            columnName = columnName.replace(quote, "");
        }
        
        // 提取类型
        TypeInfo typeInfo = extractType(parts);
        String javaType = typeInfo.javaType;
        String jdbcType = typeInfo.jdbcType;
        
        // 检查是否允许 NULL
        boolean nullable = !fieldDef.toUpperCase().contains("NOT NULL");
        
        // 检查是否自增（根据方言）
        boolean isAutoIncrement = false;
        String upperFieldDef = fieldDef.toUpperCase();
        String autoIncrementKeyword = dialect.getAutoIncrementKeyword().toUpperCase();
        
        if (dialect == DatabaseDialect.MYSQL || dialect == DatabaseDialect.H2) {
            isAutoIncrement = upperFieldDef.contains("AUTO_INCREMENT") || 
                            upperFieldDef.contains("AUTOINCREMENT");
        } else if (dialect == DatabaseDialect.POSTGRESQL) {
            isAutoIncrement = upperFieldDef.contains("SERIAL") || 
                            upperFieldDef.contains("GENERATED ALWAYS AS IDENTITY") ||
                            upperFieldDef.contains("GENERATED BY DEFAULT AS IDENTITY");
        } else if (dialect == DatabaseDialect.ORACLE) {
            isAutoIncrement = upperFieldDef.contains("GENERATED ALWAYS AS IDENTITY") ||
                            upperFieldDef.contains("GENERATED BY DEFAULT AS IDENTITY");
        } else if (dialect == DatabaseDialect.SQLSERVER) {
            isAutoIncrement = upperFieldDef.contains("IDENTITY");
        }
        
        // 提取注释
        String comment = extractComment(fieldDef);
        
        // 提取默认值
        String defaultValue = extractDefaultValue(fieldDef);
        
        // 生成属性名（驼峰命名）
        String propertyName = toCamelCase(columnName, false);
        
        return new FieldInfo(
            columnName,
            propertyName,
            javaType,
            jdbcType,
            nullable,
            comment,
            false, // 稍后设置
            isAutoIncrement,
            defaultValue
        );
    }
    
    /**
     * 类型信息
     */
    private static class TypeInfo {
        String javaType;
        String jdbcType;
        
        TypeInfo(String javaType, String jdbcType) {
            this.javaType = javaType;
            this.jdbcType = jdbcType;
        }
    }
    
    /**
     * 提取类型信息（根据数据库方言）
     */
    private TypeInfo extractType(String[] parts) {
        if (parts.length < 2) {
            return new TypeInfo("String", "VARCHAR");
        }
        
        String typeStr = parts[1].toUpperCase();
        
        // 根据数据库方言映射类型
        switch (dialect) {
            case MYSQL:
            case H2:
                return extractMySQLType(typeStr);
            case POSTGRESQL:
                return extractPostgreSQLType(typeStr);
            case ORACLE:
                return extractOracleType(typeStr);
            case SQLSERVER:
                return extractSQLServerType(typeStr);
            default:
                return extractMySQLType(typeStr);
        }
    }
    
    /**
     * MySQL/H2 类型映射
     */
    private TypeInfo extractMySQLType(String typeStr) {
        if (typeStr.startsWith("VARCHAR") || typeStr.startsWith("CHAR")) {
            return new TypeInfo("String", "VARCHAR");
        } else if (typeStr.startsWith("TEXT") || typeStr.startsWith("LONGTEXT") || 
                   typeStr.startsWith("MEDIUMTEXT") || typeStr.startsWith("TINYTEXT")) {
            return new TypeInfo("String", "VARCHAR");
        } else if (typeStr.startsWith("INT") && !typeStr.contains("BIG") && !typeStr.contains("TINY") && !typeStr.contains("SMALL")) {
            return new TypeInfo("Integer", "INTEGER");
        } else if (typeStr.startsWith("BIGINT")) {
            return new TypeInfo("Long", "BIGINT");
        } else if (typeStr.startsWith("TINYINT")) {
            return new TypeInfo("Byte", "TINYINT");
        } else if (typeStr.startsWith("SMALLINT")) {
            return new TypeInfo("Short", "SMALLINT");
        } else if (typeStr.startsWith("DECIMAL") || typeStr.startsWith("NUMERIC")) {
            return new TypeInfo("BigDecimal", "DECIMAL");
        } else if (typeStr.startsWith("DOUBLE")) {
            return new TypeInfo("Double", "DOUBLE");
        } else if (typeStr.startsWith("FLOAT")) {
            return new TypeInfo("Float", "FLOAT");
        } else if (typeStr.startsWith("DATE") && !typeStr.startsWith("DATETIME")) {
            return new TypeInfo("Date", "DATE");
        } else if (typeStr.startsWith("TIME") && !typeStr.startsWith("TIMESTAMP")) {
            return new TypeInfo("Time", "TIME");
        } else if (typeStr.startsWith("DATETIME") || typeStr.startsWith("TIMESTAMP")) {
            return new TypeInfo("Date", "TIMESTAMP");
        } else if (typeStr.startsWith("BOOLEAN") || typeStr.startsWith("BOOL")) {
            return new TypeInfo("Boolean", "BOOLEAN");
        } else if (typeStr.startsWith("BLOB") || typeStr.startsWith("LONGBLOB") || 
                   typeStr.startsWith("MEDIUMBLOB") || typeStr.startsWith("TINYBLOB")) {
            return new TypeInfo("byte[]", "BLOB");
        } else {
            return new TypeInfo("String", "VARCHAR");
        }
    }
    
    /**
     * PostgreSQL 类型映射
     */
    private TypeInfo extractPostgreSQLType(String typeStr) {
        if (typeStr.startsWith("VARCHAR") || typeStr.startsWith("CHAR") || typeStr.startsWith("TEXT")) {
            return new TypeInfo("String", "VARCHAR");
        } else if (typeStr.startsWith("INTEGER") || typeStr.startsWith("INT")) {
            return new TypeInfo("Integer", "INTEGER");
        } else if (typeStr.startsWith("BIGINT")) {
            return new TypeInfo("Long", "BIGINT");
        } else if (typeStr.startsWith("SMALLINT")) {
            return new TypeInfo("Short", "SMALLINT");
        } else if (typeStr.startsWith("DECIMAL") || typeStr.startsWith("NUMERIC")) {
            return new TypeInfo("BigDecimal", "DECIMAL");
        } else if (typeStr.startsWith("DOUBLE") || typeStr.startsWith("DOUBLE PRECISION")) {
            return new TypeInfo("Double", "DOUBLE");
        } else if (typeStr.startsWith("REAL") || typeStr.startsWith("FLOAT")) {
            return new TypeInfo("Float", "FLOAT");
        } else if (typeStr.startsWith("DATE")) {
            return new TypeInfo("Date", "DATE");
        } else if (typeStr.startsWith("TIME")) {
            return new TypeInfo("Time", "TIME");
        } else if (typeStr.startsWith("TIMESTAMP")) {
            return new TypeInfo("Date", "TIMESTAMP");
        } else if (typeStr.startsWith("BOOLEAN") || typeStr.startsWith("BOOL")) {
            return new TypeInfo("Boolean", "BOOLEAN");
        } else if (typeStr.startsWith("BYTEA") || typeStr.startsWith("BLOB")) {
            return new TypeInfo("byte[]", "BLOB");
        } else if (typeStr.startsWith("SERIAL")) {
            return new TypeInfo("Integer", "INTEGER");
        } else if (typeStr.startsWith("BIGSERIAL")) {
            return new TypeInfo("Long", "BIGINT");
        } else {
            return new TypeInfo("String", "VARCHAR");
        }
    }
    
    /**
     * Oracle 类型映射
     */
    private TypeInfo extractOracleType(String typeStr) {
        if (typeStr.startsWith("VARCHAR2") || typeStr.startsWith("VARCHAR") || 
            typeStr.startsWith("CHAR") || typeStr.startsWith("CLOB")) {
            return new TypeInfo("String", "VARCHAR");
        } else if (typeStr.startsWith("NUMBER")) {
            // Oracle NUMBER 需要根据精度判断
            if (typeStr.contains("(")) {
                String precision = typeStr.substring(typeStr.indexOf("(") + 1, typeStr.indexOf(")"));
                if (precision.contains(",")) {
                    return new TypeInfo("BigDecimal", "DECIMAL");
                } else {
                    int prec = Integer.parseInt(precision.split(",")[0]);
                    if (prec <= 9) {
                        return new TypeInfo("Integer", "INTEGER");
                    } else {
                        return new TypeInfo("Long", "BIGINT");
                    }
                }
            }
            return new TypeInfo("Long", "BIGINT");
        } else if (typeStr.startsWith("DATE") || typeStr.startsWith("TIMESTAMP")) {
            return new TypeInfo("Date", "TIMESTAMP");
        } else if (typeStr.startsWith("BLOB") || typeStr.startsWith("RAW")) {
            return new TypeInfo("byte[]", "BLOB");
        } else if (typeStr.startsWith("FLOAT") || typeStr.startsWith("BINARY_FLOAT")) {
            return new TypeInfo("Float", "FLOAT");
        } else if (typeStr.startsWith("DOUBLE") || typeStr.startsWith("BINARY_DOUBLE")) {
            return new TypeInfo("Double", "DOUBLE");
        } else {
            return new TypeInfo("String", "VARCHAR");
        }
    }
    
    /**
     * SQL Server 类型映射
     */
    private TypeInfo extractSQLServerType(String typeStr) {
        if (typeStr.startsWith("VARCHAR") || typeStr.startsWith("CHAR") || 
            typeStr.startsWith("NVARCHAR") || typeStr.startsWith("NCHAR") ||
            typeStr.startsWith("TEXT") || typeStr.startsWith("NTEXT")) {
            return new TypeInfo("String", "VARCHAR");
        } else if (typeStr.startsWith("INT")) {
            return new TypeInfo("Integer", "INTEGER");
        } else if (typeStr.startsWith("BIGINT")) {
            return new TypeInfo("Long", "BIGINT");
        } else if (typeStr.startsWith("SMALLINT")) {
            return new TypeInfo("Short", "SMALLINT");
        } else if (typeStr.startsWith("TINYINT")) {
            return new TypeInfo("Byte", "TINYINT");
        } else if (typeStr.startsWith("DECIMAL") || typeStr.startsWith("NUMERIC")) {
            return new TypeInfo("BigDecimal", "DECIMAL");
        } else if (typeStr.startsWith("FLOAT") || typeStr.startsWith("REAL")) {
            return new TypeInfo("Float", "FLOAT");
        } else if (typeStr.startsWith("DOUBLE") || typeStr.startsWith("DOUBLE PRECISION")) {
            return new TypeInfo("Double", "DOUBLE");
        } else if (typeStr.startsWith("DATE")) {
            return new TypeInfo("Date", "DATE");
        } else if (typeStr.startsWith("TIME")) {
            return new TypeInfo("Time", "TIME");
        } else if (typeStr.startsWith("DATETIME") || typeStr.startsWith("DATETIME2") ||
                   typeStr.startsWith("TIMESTAMP") || typeStr.startsWith("SMALLDATETIME")) {
            return new TypeInfo("Date", "TIMESTAMP");
        } else if (typeStr.startsWith("BIT")) {
            return new TypeInfo("Boolean", "BOOLEAN");
        } else if (typeStr.startsWith("BINARY") || typeStr.startsWith("VARBINARY") ||
                   typeStr.startsWith("IMAGE")) {
            return new TypeInfo("byte[]", "BLOB");
        } else {
            return new TypeInfo("String", "VARCHAR");
        }
    }
    
    /**
     * 提取注释（根据数据库方言）
     */
    private String extractComment(String fieldDef) {
        // MySQL: COMMENT '注释'
        Pattern pattern = Pattern.compile("(?i)COMMENT\\s+['\"]([^'\"]*)['\"]");
        Matcher matcher = pattern.matcher(fieldDef);
        if (matcher.find()) {
            return matcher.group(1);
        }
        
        // PostgreSQL/Oracle: COMMENT ON COLUMN (在表级别，这里简化处理)
        // SQL Server: 使用扩展属性，这里简化处理
        
        return "";
    }
    
    /**
     * 提取默认值
     */
    private String extractDefaultValue(String fieldDef) {
        Pattern pattern = Pattern.compile("(?i)DEFAULT\\s+([^,\\s]+)");
        Matcher matcher = pattern.matcher(fieldDef);
        if (matcher.find()) {
            String value = matcher.group(1);
            if (value.startsWith("'") && value.endsWith("'")) {
                return value.substring(1, value.length() - 1);
            }
            return value;
        }
        return null;
    }
    
    /**
     * 提取主键（根据数据库方言）
     */
    private List<String> extractPrimaryKeys(String ddl) {
        List<String> primaryKeys = new ArrayList<>();
        String quote = Pattern.quote(dialect.getIdentifierQuote());
        
        // 方式1: PRIMARY KEY (column1, column2)
        String patternStr1;
        if (dialect == DatabaseDialect.SQLSERVER) {
            patternStr1 = "(?i)PRIMARY\\s+KEY\\s*\\(([^)]+)\\)";
        } else {
            patternStr1 = "(?i)PRIMARY\\s+KEY\\s*\\(([^)]+)\\)";
        }
        
        Pattern pattern1 = Pattern.compile(patternStr1, Pattern.CASE_INSENSITIVE);
        Matcher matcher1 = pattern1.matcher(ddl);
        if (matcher1.find()) {
            String[] keys = matcher1.group(1).split(",");
            for (String key : keys) {
                String cleanKey = key.trim();
                if (dialect == DatabaseDialect.SQLSERVER) {
                    cleanKey = cleanKey.replace("[", "").replace("]", "");
                } else {
                    cleanKey = cleanKey.replace(quote, "");
                }
                primaryKeys.add(cleanKey);
            }
        }
        
        // 方式2: 字段定义中的 PRIMARY KEY
        String patternStr2;
        if (dialect == DatabaseDialect.SQLSERVER) {
            patternStr2 = "(?:\\[)?([a-zA-Z_][a-zA-Z0-9_]*)(?:\\])?\\s+[^,]+\\s+PRIMARY\\s+KEY";
        } else {
            patternStr2 = "(?:" + quote + ")?([a-zA-Z_][a-zA-Z0-9_]*)(?:" + quote + ")?\\s+[^,]+\\s+PRIMARY\\s+KEY";
        }
        
        Pattern pattern2 = Pattern.compile(patternStr2, Pattern.CASE_INSENSITIVE);
        Matcher matcher2 = pattern2.matcher(ddl);
        if (matcher2.find()) {
            String key = matcher2.group(1);
            if (!primaryKeys.contains(key)) {
                primaryKeys.add(key);
            }
        }
        
        return primaryKeys;
    }
    
    /**
     * 提取表注释
     */
    private String extractTableComment(String ddl) {
        Pattern pattern = Pattern.compile("(?i)COMMENT\\s*=\\s*['\"]([^'\"]*)['\"]");
        Matcher matcher = pattern.matcher(ddl);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return "";
    }
    
    /**
     * 转换为驼峰命名
     */
    private String toCamelCase(String name, boolean capitalizeFirst) {
        String[] parts = name.split("_");
        StringBuilder result = new StringBuilder();
        
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) {
                continue;
            }
            
            char firstChar;
            if (i == 0 && !capitalizeFirst) {
                firstChar = Character.toLowerCase(part.charAt(0));
            } else {
                firstChar = Character.toUpperCase(part.charAt(0));
            }
            
            result.append(firstChar);
            if (part.length() > 1) {
                result.append(part.substring(1).toLowerCase());
            }
        }
        
        return result.toString();
    }
}

