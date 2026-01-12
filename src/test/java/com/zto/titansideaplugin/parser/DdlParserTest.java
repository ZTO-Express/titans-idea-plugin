package com.zto.titansideaplugin.parser;

import com.zto.titansideaplugin.model.DatabaseDialect;

public class DdlParserTest {
    public static void main(String[] args) {
        String ddlWithComments = """
            CREATE TABLE user (
                id BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID -- 这是注释',
                name VARCHAR(50) NOT NULL COMMENT '用户名',
                -- 这是字段注释
                age INT(11) DEFAULT 0 COMMENT '年龄',
                create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
                -- 这是表末尾的注释
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';
            """;
        
        System.out.println("原始DDL:");
        System.out.println(ddlWithComments);
        System.out.println("\n清理后的DDL:");
        String cleaned = MetadataBasedDdlParser.cleanDdlForH2(ddlWithComments, DatabaseDialect.MYSQL);
        System.out.println(cleaned);
    }
}