package com.zto.titansideaplugin.parser;

import com.zto.titansideaplugin.model.DatabaseDialect;
import com.zto.titansideaplugin.model.FieldInfo;
import com.zto.titansideaplugin.model.TableInfo;
import org.h2.tools.RunScript;
import com.intellij.openapi.diagnostic.Logger;

import java.io.StringReader;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 基于 JDBC 元数据的 DDL 解析器
 * 
 * 优势：
 * 1. 不需要手动解析 DDL 语句，避免各种语法差异
 * 2. 直接使用数据库的元数据，信息准确可靠
 * 3. 支持所有数据库方言（通过 H2 的兼容模式）
 * 4. 自动处理复杂类型映射
 */
public class MetadataBasedDdlParser {
    
    private static final String JDBC_DRIVER = "org.h2.Driver";
    private static final String JDBC_USER = "sa";
    private static final String JDBC_PASSWORD = "";

    private static final Logger LOG = Logger.getInstance(MetadataBasedDdlParser.class);
    
    private DatabaseDialect dialect = DatabaseDialect.MYSQL;
    
    /**
     * 设置数据库方言
     */
    public void setDialect(DatabaseDialect dialect) {
        this.dialect = dialect != null ? dialect : DatabaseDialect.MYSQL;
    }
    
    /**
     * 通过执行 DDL 并读取元数据来解析表结构
     * 
     * @param ddl DDL 建表语句
     * @return 表信息，解析失败时返回null
     */
    public TableInfo parse(String ddl) {
        if (ddl == null || ddl.trim().isEmpty()) {
            LOG.warn("DDL语句为空，无法解析");
            return null;
        }
        
        String url = getH2Url(dialect);
        LOG.info("开始解析DDL语句，使用数据库方言: " + dialect);
        
        try {
            Class.forName(JDBC_DRIVER);
            
            try (Connection conn = DriverManager.getConnection(url, JDBC_USER, JDBC_PASSWORD)) {
                // 1. 清理可能存在的表
                try {
                    RunScript.execute(conn, new StringReader("DROP ALL OBJECTS;"));
                } catch (Exception e) {
                    // 忽略
                }
                
                // 2. 执行 DDL（清理不兼容的语法）
                String cleanDdl = cleanDdlForH2(ddl, dialect);
                RunScript.execute(conn, new StringReader(cleanDdl));
                
                // 3. 提交事务，确保表已创建（H2 可能需要）
                conn.commit();
                
                // 4. 从元数据读取表信息
                DatabaseMetaData metaData = conn.getMetaData();
                
                // 获取表名（从 DDL 中提取，或从元数据中获取）
                String tableName = extractTableNameFromDdl(ddl);
                if (tableName == null || tableName.isEmpty()) {
                    // 如果无法从 DDL 提取，尝试从元数据获取第一个表
                    ResultSet tables = metaData.getTables(null, null, null, new String[]{"TABLE"});
                    if (tables.next()) {
                        tableName = tables.getString("TABLE_NAME");
                    }
                    tables.close();
                }
                
                if (tableName == null || tableName.isEmpty()) {
                    LOG.error("无法从DDL中提取表名，请检查DDL语句格式");
                    return null;
                }
                
                LOG.info("成功提取表名: " + tableName);
                
                // 5. 验证表是否存在（调试用）
                ResultSet tables = metaData.getTables(null, null, tableName, new String[]{"TABLE"});
                boolean tableExists = tables.next();
                tables.close();
                
                if (!tableExists) {
                    // 尝试大写表名
                    tables = metaData.getTables(null, null, tableName.toUpperCase(), new String[]{"TABLE"});
                    if (tables.next()) {
                        tableName = tables.getString("TABLE_NAME");
                    }
                    tables.close();
                }
                
                // 6. 读取字段信息
                List<FieldInfo> fields = readFields(metaData, tableName);
                
                // 5. 读取主键信息
                List<String> primaryKeys = readPrimaryKeys(metaData, tableName);
                
                // 6. 标记主键字段
                for (FieldInfo field : fields) {
                    if (primaryKeys.contains(field.getColumnName())) {
                        field.setPrimaryKey(true);
                    }
                }
                
                // 7. 生成类名
                String className = toCamelCase(tableName, true);
                
                // 8. 提取表注释（从 DDL 中，因为元数据可能不包含）
                String comment = extractTableCommentFromDdl(ddl);
                
                LOG.info("DDL解析完成 - 表名: " + tableName + ", 类名: " + className + 
                        ", 字段数: " + fields.size() + ", 主键数: " + primaryKeys.size());
                
                return new TableInfo(tableName, className, fields, primaryKeys, comment);
            }
        } catch (ClassNotFoundException e) {
            LOG.error("H2数据库驱动未找到，请检查依赖配置", e);
            return null;
        } catch (SQLException e) {
            LOG.error("数据库操作失败: " + e.getMessage(), e);
            return null;
        } catch (Exception e) {
            LOG.error("DDL解析过程中发生未知错误: " + e.getMessage(), e);
            return null;
        }
    }
    
    /**
     * 根据数据库方言获取 H2 连接 URL
     */
    private String getH2Url(DatabaseDialect dialect) {
        String mode;
        switch (dialect) {
            case MYSQL:
                mode = "MySQL";
                break;
            case POSTGRESQL:
                mode = "PostgreSQL";
                break;
            case ORACLE:
                mode = "Oracle";
                break;
            case SQLSERVER:
                mode = "SQLServer";
                break;
            default:
                mode = "MySQL";
        }
        // 添加DATABASE_TO_UPPER=false参数，防止H2自动将列名转换为大写
        return "jdbc:h2:mem:parse_" + System.currentTimeMillis() + ";MODE=" + mode + ";DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false";
    }
    
    /**
     * 清理 DDL，移除 H2 不兼容的语法
     * 这是一个更彻底的清理，确保 H2 能够解析 DDL
     * 
     * 这是一个公共静态方法，可以在多个地方统一调用，避免代码重复
     * 
     * @param ddl 原始 DDL 语句
     * @param dialect 数据库方言
     * @return 清理后的 DDL 语句
     */
    public static String cleanDdlForH2(String ddl, DatabaseDialect dialect) {
        String result = ddl;
        
        // 0. 先移除单行注释（-- 到行尾）
        result = result.replaceAll("--.*?(\r?\n|$)", " ");
        
        if (dialect == DatabaseDialect.MYSQL) {
            // 按顺序处理，确保不会相互干扰
            
            // 1. 先处理字段定义中的 CHARACTER SET 和 COLLATE（必须在其他处理之前）
            // 匹配模式：CHARACTER SET utf8mb4 COLLATE utf8mb4_bin
            // 使用更精确的匹配，避免误删
            result = result.replaceAll("(?i)\\s+CHARACTER\\s+SET\\s+\\w+(?:\\s+COLLATE\\s+\\w+)?", "");
            // 单独处理可能残留的 COLLATE（不在 CHARACTER SET 后面的）
            result = result.replaceAll("(?i)\\s+COLLATE\\s+\\w+", "");
            
            // 2. 移除类型定义中的精度（如 bigint(20) -> bigint）
            // 注意：需要保留 varchar(32) 这样的长度定义，只移除整数类型的精度
            result = result.replaceAll("(?i)\\b(bigint|int|tinyint|smallint|mediumint)\\((\\d+)\\)", "$1");
            // 注意：char 类型需要保留长度，H2 需要 char(1) 而不是 char
            // 所以这里不处理 char，保留原样
            
            // 3. 移除 UNSIGNED 关键字（必须在类型处理之后）
            result = result.replaceAll("(?i)\\s+UNSIGNED\\s+", " ");
            result = result.replaceAll("(?i)\\s+UNSIGNED(?=\\s|$)", "");
            
            // 4. 移除 ON UPDATE CURRENT_TIMESTAMP（H2 不支持）
            result = result.replaceAll("(?i)\\s+ON\\s+UPDATE\\s+CURRENT_TIMESTAMP", "");
            
            // 5. 移除索引定义中的 USING BTREE/USING HASH
            result = result.replaceAll("(?i)\\s+USING\\s+BTREE", "");
            result = result.replaceAll("(?i)\\s+USING\\s+HASH", "");
            
            // 6. 移除分布式数据库特有的语法（DorisDB/StarRocks 等）
            // PARTITION BY RANGE(...) (PARTITION ...) - 分区定义（可能跨多行，需要特殊处理）
            // 使用 DOTALL 模式匹配多行内容
            // 先尝试匹配到字符串末尾的所有分区定义（最可靠的方式）
            result = result.replaceAll("(?is)\\s+PARTITION\\s+BY\\s+RANGE.*$", "");
            // 如果 DDL 中有分号，也尝试匹配到分号
            result = result.replaceAll("(?is)\\s+PARTITION\\s+BY\\s+RANGE[^;]*", "");
            
            // DISTRIBUTED BY HASH(...) BUCKETS ...
            result = result.replaceAll("(?i)\\s+DISTRIBUTED\\s+BY\\s+HASH\\s*\\([^)]+\\)\\s+BUCKETS\\s+\\d+", "");
            // PROPERTIES (...)
            result = result.replaceAll("(?i)\\s+PROPERTIES\\s*\\([^)]*\\)", "");
            // 单独处理可能残留的 PROPERTIES
            result = result.replaceAll("(?i)\\s+PROPERTIES\\s*\\([^)]*$", "");
            
            // 7. 移除表级别的选项（必须在最后处理，避免影响字段定义）
            result = result
                    .replaceAll("(?i)\\s+ENGINE\\s*=\\s*\\w+", "")
                    .replaceAll("(?i)\\s+DEFAULT\\s+CHARACTER\\s+SET\\s*=\\s*\\w+", "")
                    .replaceAll("(?i)\\s+COLLATE\\s*=\\s*\\w+", "")
                    .replaceAll("(?i)\\s+ROW_FORMAT\\s*=\\s*\\w+", "")
                    .replaceAll("(?i)\\s+COMMENT\\s*=\\s*'[^']*'\\s*;?$", "")
                    .replaceAll("(?i)\\s+AUTO_INCREMENT\\s*=\\s*\\d+", "")
                    .replaceAll("(?i)\\s+DEFAULT\\s+CHARSET\\s*=\\s*\\w+", "");
        } else if (dialect == DatabaseDialect.POSTGRESQL) {
            result = result
                    .replaceAll("(?i)\\s+WITH\\s*\\([^)]+\\)", "")
                    .replaceAll("(?i)\\s+TABLESPACE\\s+\\w+", "");
        } else if (dialect == DatabaseDialect.ORACLE) {
            result = result
                    .replaceAll("(?i)\\s+TABLESPACE\\s+\\w+", "")
                    .replaceAll("(?i)\\s+STORAGE\\s*\\([^)]+\\)", "");
        } else if (dialect == DatabaseDialect.SQLSERVER) {
            result = result
                    .replaceAll("(?i)\\s+ON\\s+\\[PRIMARY\\]", "")
                    .replaceAll("(?i)\\s+WITH\\s*\\([^)]+\\)", "");
        }
        
        // 通用清理：移除多余的空白字符和连续的空格
        result = result.replaceAll("\\s+", " ").trim();
        
        // 清理可能出现的连续逗号
        result = result.replaceAll(",\\s*,", ",");
        
        // 清理字段定义末尾可能出现的多余逗号（在 PRIMARY KEY 等之前）
        // 但需要确保在字段定义和约束之间有一个逗号
        // H2 要求字段定义和约束之间必须有逗号分隔
        
        // 匹配模式：字段定义结束（以 ' 结尾的注释）后直接跟约束，需要添加逗号
        // 处理 COMMENT '...' 后直接跟 PRIMARY KEY/UNIQUE KEY/KEY 的情况
        result = result.replaceAll("(COMMENT\\s+'[^']*')\\s+(PRIMARY\\s+KEY|UNIQUE\\s+KEY|KEY\\s+)", "$1 , $2");
        
        // 处理 DEFAULT '...' COMMENT '...' 后直接跟约束的情况
        result = result.replaceAll("(DEFAULT\\s+'[^']*'\\s+COMMENT\\s+'[^']*')\\s+(PRIMARY\\s+KEY|UNIQUE\\s+KEY|KEY\\s+)", "$1 , $2");
        
        // 处理 NOT NULL COMMENT '...' 后直接跟约束的情况
        result = result.replaceAll("(NOT\\s+NULL\\s+COMMENT\\s+'[^']*')\\s+(PRIMARY\\s+KEY|UNIQUE\\s+KEY|KEY\\s+)", "$1 , $2");
        
        // 处理 DEFAULT '...' 后直接跟约束的情况（没有 COMMENT）
        result = result.replaceAll("(DEFAULT\\s+'[^']*')\\s+(PRIMARY\\s+KEY|UNIQUE\\s+KEY|KEY\\s+)", "$1 , $2");
        
        // 处理 NOT NULL 后直接跟约束的情况（没有 COMMENT 和 DEFAULT）
        result = result.replaceAll("(NOT\\s+NULL)\\s+(PRIMARY\\s+KEY|UNIQUE\\s+KEY|KEY\\s+)", "$1 , $2");
        
        // 处理 ) 后直接跟 UNIQUE KEY/PRIMARY KEY 的情况
        // MySQL 语法：) UNIQUE KEY(...) 或 ) , UNIQUE KEY(...) COMMENT '...'
        // H2 语法要求：UNIQUE KEY(...) 必须在 ) 之前
        // 需要将 ) 后的约束移到 ) 之前
        
        // 匹配模式：) [ , ] [COMMENT '...'] UNIQUE KEY/PRIMARY KEY/KEY
        java.util.regex.Pattern constraintAfterBrace = java.util.regex.Pattern.compile(
            "\\)\\s*(?:,\\s*)?(?:COMMENT\\s+'[^']*'\\s*)?(UNIQUE\\s+KEY\\s*\\([^)]+\\)|PRIMARY\\s+KEY\\s*\\([^)]+\\)|KEY\\s+\\w+\\s*\\([^)]+\\))",
            java.util.regex.Pattern.CASE_INSENSITIVE
        );
        java.util.regex.Matcher matcher = constraintAfterBrace.matcher(result);
        if (matcher.find()) {
            String constraint = matcher.group(1);
            int bracePos = matcher.start(); // ) 的位置
            String beforeBrace = result.substring(0, bracePos); // ) 之前的内容（不包含 )）
            String afterConstraint = result.substring(matcher.end()); // 约束之后的内容
            
            // 在最后一个字段定义后添加约束，然后添加 )
            // 查找最后一个字段定义的结束位置（最后一个 COMMENT '...' 或 DEFAULT '...' 或 NOT NULL）
            String newBeforeBrace = beforeBrace.replaceFirst(
                "(COMMENT\\s+'[^']*'|DEFAULT\\s+'[^']*'|NOT\\s+NULL)(\\s*)$",
                "$1 , " + constraint + "$2"
            );
            
            // 如果替换没有生效（没有找到匹配），尝试更简单的模式
            if (newBeforeBrace.equals(beforeBrace)) {
                // 在最后一个字段的末尾添加约束（查找最后一个逗号后的内容）
                newBeforeBrace = beforeBrace.replaceFirst(
                    "([^,)]+)(\\s*)$",
                    "$1 , " + constraint + "$2"
                );
            }
            
            // 移除 ) 后的约束和可能的 COMMENT（已经在 afterConstraint 中）
            String newAfterConstraint = afterConstraint.replaceFirst(
                "(?:COMMENT\\s+'[^']*'\\s*)?",
                ""
            );
            
            // 组合：beforeBrace + , constraint + ) + afterConstraint
            result = newBeforeBrace + " )" + newAfterConstraint;
        }
        
        // 处理字段定义后直接跟 COMMENT（表注释）的情况
        // 例如：) COMMENT '表注释' DISTRIBUTED BY ...
        result = result.replaceAll("\\)\\s+COMMENT\\s+'[^']*'\\s+(DISTRIBUTED|PROPERTIES)", ") $1");
        
        // 移除 ) 后残留的 COMMENT（表注释）
        result = result.replaceAll("\\)\\s+COMMENT\\s+'[^']*'", ")");
        
        // 清理可能出现的双空格和多余逗号
        result = result.replaceAll("\\s{2,}", " ");
        result = result.replaceAll(",\\s*,", ",");
        
        return result;
    }
    
    /**
     * 从 DDL 中提取表名（用于元数据查询）
     */
    private String extractTableNameFromDdl(String ddl) {
        String normalizedDdl = ddl.replaceAll("\\s+", " ").trim();
        String quote = dialect.getIdentifierQuote();
        String patternStr;
        
        if (dialect == DatabaseDialect.SQLSERVER) {
            patternStr = "(?i)CREATE\\s+TABLE\\s+(?:\\[)?([a-zA-Z_][a-zA-Z0-9_]*)(?:\\])?";
        } else {
            patternStr = "(?i)CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?(?:"
                    + java.util.regex.Pattern.quote(quote) + ")?([a-zA-Z_][a-zA-Z0-9_]*)"
                    + "(?:" + java.util.regex.Pattern.quote(quote) + ")?";
        }
        
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(patternStr);
        java.util.regex.Matcher matcher = pattern.matcher(normalizedDdl);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }
    
    /**
     * 读取字段信息
     */
    private List<FieldInfo> readFields(DatabaseMetaData metaData, String tableName) throws SQLException {
        List<FieldInfo> fields = new ArrayList<>();
        
        // H2 可能需要使用大写表名，或者使用模式匹配
        // 尝试多种方式查找表
        String[] tableNameVariants = {
            tableName,
            tableName.toUpperCase(),
            tableName.toLowerCase(),
            "%" // 通配符，匹配所有表
        };
        
        ResultSet columns = null;
        for (String tableNameVariant : tableNameVariants) {
            try {
                columns = metaData.getColumns(null, null, tableNameVariant, null);
                if (columns.next()) {
                    // 找到了，重置游标并处理
                    columns.beforeFirst();
                    break;
                }
                columns.close();
                columns = null;
            } catch (SQLException e) {
                if (columns != null) {
                    try {
                        columns.close();
                    } catch (SQLException ignored) {
                    }
                    columns = null;
                }
            }
        }
        
        // 如果还是没找到，尝试直接查询 INFORMATION_SCHEMA
        if (columns == null || !columns.next()) {
            if (columns != null) {
                columns.close();
            }
            // 使用 INFORMATION_SCHEMA 直接查询
            return readFieldsFromInformationSchema(metaData.getConnection(), tableName);
        }
        
        // 重置游标
        columns.beforeFirst();
        
        while (columns.next()) {
            String columnName = columns.getString("COLUMN_NAME");
            int dataType = columns.getInt("DATA_TYPE");
            String typeName = columns.getString("TYPE_NAME");
            int columnSize = columns.getInt("COLUMN_SIZE");
            int decimalDigits = columns.getInt("DECIMAL_DIGITS");
            int nullable = columns.getInt("NULLABLE");
            String remarks = columns.getString("REMARKS");
            String columnDef = columns.getString("COLUMN_DEF");
            String isAutoIncrementStr = columns.getString("IS_AUTOINCREMENT");
            boolean isAutoIncrement = "YES".equalsIgnoreCase(isAutoIncrementStr);
            
            // 类型映射
            TypeMapping typeMapping = mapJdbcTypeToJava(dataType, typeName, columnSize, decimalDigits);
            
            // 生成属性名
            String propertyName = toCamelCase(columnName, false);
            
            FieldInfo field = new FieldInfo(
                columnName,
                propertyName,
                typeMapping.javaType,
                typeMapping.jdbcType,
                nullable == DatabaseMetaData.columnNullable,
                remarks != null ? remarks : "",
                false, // 主键稍后设置
                isAutoIncrement,
                columnDef
            );
            
            fields.add(field);
        }
        
        columns.close();
        
        return fields;
    }
    
    /**
     * 从 INFORMATION_SCHEMA 读取字段信息（备用方案）
     */
    private List<FieldInfo> readFieldsFromInformationSchema(Connection conn, String tableName) throws SQLException {
        List<FieldInfo> fields = new ArrayList<>();
        
        // 使用 INFORMATION_SCHEMA.COLUMNS 查询
        String sql = "SELECT COLUMN_NAME, DATA_TYPE, TYPE_NAME, CHARACTER_MAXIMUM_LENGTH, " +
                     "NUMERIC_PRECISION, NUMERIC_SCALE, IS_NULLABLE, COLUMN_DEFAULT, " +
                     "COLUMN_COMMENT " +
                     "FROM INFORMATION_SCHEMA.COLUMNS " +
                     "WHERE TABLE_NAME = ? OR UPPER(TABLE_NAME) = UPPER(?) " +
                     "ORDER BY ORDINAL_POSITION";
        
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, tableName);
            stmt.setString(2, tableName);
            
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    String columnName = rs.getString("COLUMN_NAME");
                    String dataType = rs.getString("DATA_TYPE");
                    String typeName = rs.getString("TYPE_NAME");
                    Integer columnSize = rs.getObject("CHARACTER_MAXIMUM_LENGTH", Integer.class);
                    Integer precision = rs.getObject("NUMERIC_PRECISION", Integer.class);
                    Integer scale = rs.getObject("NUMERIC_SCALE", Integer.class);
                    String isNullable = rs.getString("IS_NULLABLE");
                    String columnDef = rs.getString("COLUMN_DEFAULT");
                    String remarks = rs.getString("COLUMN_COMMENT");
                    
                    // 映射 JDBC 类型
                    int jdbcType = mapTypeNameToJdbcType(dataType, typeName);
                    
                    // 类型映射
                    TypeMapping typeMapping = mapJdbcTypeToJava(
                        jdbcType, 
                        typeName, 
                        columnSize != null ? columnSize : (precision != null ? precision : 0),
                        scale != null ? scale : 0
                    );
                    
                    // 生成属性名
                    String propertyName = toCamelCase(columnName, false);
                    
                    // 检查是否自增（通过类型名判断）
                    boolean isAutoIncrement = typeName != null && 
                        (typeName.toUpperCase().contains("SERIAL") || 
                         typeName.toUpperCase().contains("IDENTITY") ||
                         typeName.toUpperCase().contains("AUTO_INCREMENT"));
                    
                    FieldInfo field = new FieldInfo(
                        columnName,
                        propertyName,
                        typeMapping.javaType,
                        typeMapping.jdbcType,
                        "YES".equalsIgnoreCase(isNullable),
                        remarks != null ? remarks : "",
                        false, // 主键稍后设置
                        isAutoIncrement,
                        columnDef
                    );
                    
                    fields.add(field);
                }
            }
        }
        
        return fields;
    }
    
    /**
     * 将类型名称映射到 JDBC 类型代码
     */
    private int mapTypeNameToJdbcType(String dataType, String typeName) {
        if (dataType == null && typeName == null) {
            return Types.VARCHAR;
        }
        
        String upperType = (dataType != null ? dataType : typeName).toUpperCase();
        
        if (upperType.contains("VARCHAR") || upperType.contains("CHAR") || 
            upperType.contains("TEXT") || upperType.contains("CLOB")) {
            return Types.VARCHAR;
        } else if (upperType.contains("INTEGER") || upperType.contains("INT")) {
            return Types.INTEGER;
        } else if (upperType.contains("BIGINT")) {
            return Types.BIGINT;
        } else if (upperType.contains("SMALLINT")) {
            return Types.SMALLINT;
        } else if (upperType.contains("TINYINT")) {
            return Types.TINYINT;
        } else if (upperType.contains("DECIMAL") || upperType.contains("NUMERIC")) {
            return Types.DECIMAL;
        } else if (upperType.contains("DOUBLE")) {
            return Types.DOUBLE;
        } else if (upperType.contains("FLOAT") || upperType.contains("REAL")) {
            return Types.FLOAT;
        } else if (upperType.contains("DATE") && !upperType.contains("TIME")) {
            return Types.DATE;
        } else if (upperType.contains("TIME") && !upperType.contains("STAMP")) {
            return Types.TIME;
        } else if (upperType.contains("TIMESTAMP")) {
            return Types.TIMESTAMP;
        } else if (upperType.contains("BOOLEAN") || upperType.contains("BOOL") || upperType.contains("BIT")) {
            return Types.BOOLEAN;
        } else if (upperType.contains("BLOB") || upperType.contains("BINARY")) {
            return Types.BLOB;
        }
        
        return Types.VARCHAR;
    }
    
    /**
     * 读取主键信息
     */
    private List<String> readPrimaryKeys(DatabaseMetaData metaData, String tableName) throws SQLException {
        List<String> primaryKeys = new ArrayList<>();
        
        try (ResultSet pkResultSet = metaData.getPrimaryKeys(null, null, tableName)) {
            while (pkResultSet.next()) {
                String pkColumn = pkResultSet.getString("COLUMN_NAME");
                primaryKeys.add(pkColumn);
            }
        }
        
        return primaryKeys;
    }
    
    /**
     * JDBC 类型到 Java 类型的映射
     */
    private static class TypeMapping {
        String javaType;
        String jdbcType;
        
        TypeMapping(String javaType, String jdbcType) {
            this.javaType = javaType;
            this.jdbcType = jdbcType;
        }
    }
    
    /**
     * 将 JDBC 类型映射到 Java 类型
     */
    private TypeMapping mapJdbcTypeToJava(int sqlType, String typeName, int columnSize, int decimalDigits) {
        // 根据 JDBC 类型代码映射
        switch (sqlType) {
            case Types.VARCHAR:
            case Types.CHAR:
            case Types.LONGVARCHAR:
            case Types.NVARCHAR:
            case Types.NCHAR:
            case Types.LONGNVARCHAR:
                return new TypeMapping("String", "VARCHAR");
                
            case Types.INTEGER:
                return new TypeMapping("Integer", "INTEGER");
                
            case Types.BIGINT:
                return new TypeMapping("Long", "BIGINT");
                
            case Types.SMALLINT:
                return new TypeMapping("Short", "SMALLINT");
                
            case Types.TINYINT:
                return new TypeMapping("Byte", "TINYINT");
                
            case Types.DECIMAL:
            case Types.NUMERIC:
                return new TypeMapping("BigDecimal", "DECIMAL");
                
            case Types.DOUBLE:
                return new TypeMapping("Double", "DOUBLE");
                
            case Types.FLOAT:
            case Types.REAL:
                return new TypeMapping("Float", "FLOAT");
                
            case Types.DATE:
                return new TypeMapping("Date", "DATE");
                
            case Types.TIME:
                return new TypeMapping("Time", "TIME");
                
            case Types.TIMESTAMP:
            case Types.TIMESTAMP_WITH_TIMEZONE:
                return new TypeMapping("Date", "TIMESTAMP");
                
            case Types.BOOLEAN:
            case Types.BIT:
                return new TypeMapping("Boolean", "BOOLEAN");
                
            case Types.BLOB:
            case Types.BINARY:
            case Types.VARBINARY:
            case Types.LONGVARBINARY:
                return new TypeMapping("byte[]", "BLOB");
                
            case Types.CLOB:
            case Types.NCLOB:
                return new TypeMapping("String", "VARCHAR");
                
            default:
                // 根据类型名称尝试推断
                if (typeName != null) {
                    String upperTypeName = typeName.toUpperCase();
                    if (upperTypeName.contains("TEXT")) {
                        return new TypeMapping("String", "VARCHAR");
                    } else if (upperTypeName.contains("SERIAL")) {
                        return new TypeMapping("Integer", "INTEGER");
                    } else if (upperTypeName.contains("BIGSERIAL")) {
                        return new TypeMapping("Long", "BIGINT");
                    }
                }
                return new TypeMapping("String", "VARCHAR");
        }
    }
    
    /**
     * 从 DDL 中提取表注释
     */
    private String extractTableCommentFromDdl(String ddl) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("(?i)COMMENT\\s*=\\s*['\"]([^'\"]*)['\"]");
        java.util.regex.Matcher matcher = pattern.matcher(ddl);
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

