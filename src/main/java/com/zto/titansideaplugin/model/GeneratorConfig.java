package com.zto.titansideaplugin.model;

/**
 * 生成器配置
 */
public class GeneratorConfig {
    // 包名配置
    private String entityPackage = "com.example.entity";
    private String mapperPackage = "com.example.mapper";
    private String xmlPackage = "mapper";
    
    // 目录配置
    private String entityDir = "src/main/java";
    private String mapperDir = "src/main/java";
    private String xmlDir = "src/main/resources/mapper";
    
    // 模块配置
    private String moduleName; // 模块名称，null 表示使用项目根目录
    
    // 数据库方言配置
    private DatabaseDialect databaseDialect = DatabaseDialect.MYSQL;
    
    // 其他配置
    private String author = "Generator";
    
    // Example生成配置
    private boolean enableExample = false; // 默认不生成Example类

    public GeneratorConfig() {
    }

    // Getters and Setters
    public String getEntityPackage() {
        return entityPackage;
    }

    public void setEntityPackage(String entityPackage) {
        this.entityPackage = entityPackage;
    }

    public String getMapperPackage() {
        return mapperPackage;
    }

    public void setMapperPackage(String mapperPackage) {
        this.mapperPackage = mapperPackage;
    }

    public String getXmlPackage() {
        return xmlPackage;
    }

    public void setXmlPackage(String xmlPackage) {
        this.xmlPackage = xmlPackage;
    }

    public String getEntityDir() {
        return entityDir;
    }

    public void setEntityDir(String entityDir) {
        this.entityDir = entityDir;
    }

    public String getMapperDir() {
        return mapperDir;
    }

    public void setMapperDir(String mapperDir) {
        this.mapperDir = mapperDir;
    }

    public String getXmlDir() {
        return xmlDir;
    }

    public void setXmlDir(String xmlDir) {
        this.xmlDir = xmlDir;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getModuleName() {
        return moduleName;
    }

    public void setModuleName(String moduleName) {
        this.moduleName = moduleName;
    }

    public DatabaseDialect getDatabaseDialect() {
        return databaseDialect;
    }

    public void setDatabaseDialect(DatabaseDialect databaseDialect) {
        this.databaseDialect = databaseDialect;
    }

    public boolean isEnableExample() {
        return enableExample;
    }

    public void setEnableExample(boolean enableExample) {
        this.enableExample = enableExample;
    }
}
