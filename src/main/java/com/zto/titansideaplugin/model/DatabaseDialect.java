package com.zto.titansideaplugin.model;

/**
 * 数据库方言枚举
 */
public enum DatabaseDialect {
    MYSQL("MySQL", "`", "AUTO_INCREMENT", "COMMENT"),
    POSTGRESQL("PostgreSQL", "\"", "SERIAL", "COMMENT ON"),
    ORACLE("Oracle", "\"", "GENERATED ALWAYS AS IDENTITY", "COMMENT ON"),
    SQLSERVER("SQL Server", "[", "IDENTITY", "--"),
    H2("H2", "\"", "AUTO_INCREMENT", "COMMENT");
    
    private final String name;
    private final String identifierQuote;  // 标识符引号
    private final String autoIncrementKeyword;  // 自增关键字
    private final String commentKeyword;  // 注释关键字
    
    DatabaseDialect(String name, String identifierQuote, String autoIncrementKeyword, String commentKeyword) {
        this.name = name;
        this.identifierQuote = identifierQuote;
        this.autoIncrementKeyword = autoIncrementKeyword;
        this.commentKeyword = commentKeyword;
    }
    
    public String getName() {
        return name;
    }
    
    public String getIdentifierQuote() {
        return identifierQuote;
    }
    
    public String getAutoIncrementKeyword() {
        return autoIncrementKeyword;
    }
    
    public String getCommentKeyword() {
        return commentKeyword;
    }
    
    @Override
    public String toString() {
        return name;
    }
}

