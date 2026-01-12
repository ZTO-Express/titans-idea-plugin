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
    private String xmlDir = "src/main/resources";
    
    // 模块配置
    private String moduleName; // 模块名称，null 表示使用项目根目录
    
    // 数据库方言配置
    private DatabaseDialect databaseDialect = DatabaseDialect.MYSQL;
    
    // 其他配置
    private String author = "Generator";
    
    // Example生成配置
    private boolean enableExample = false; // 默认不生成Example类
    
    // tk.mybatis配置
    private boolean useTkMapper = true; // 默认使用tk.mybatis（保持当前行为）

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
    
    public boolean isUseTkMapper() {
        return useTkMapper;
    }

    public void setUseTkMapper(boolean useTkMapper) {
        this.useTkMapper = useTkMapper;
    }
    
    /**
     * 验证配置是否有效
     * @return 验证结果，如果有错误则返回错误信息列表
     */
    public java.util.List<String> validate() {
        java.util.List<String> errors = new java.util.ArrayList<>();
        
        // 验证包名
        if (!isValidPackageName(entityPackage)) {
            errors.add("实体类包名格式不正确: " + entityPackage);
        }
        if (!isValidPackageName(mapperPackage)) {
            errors.add("Mapper包名格式不正确: " + mapperPackage);
        }
        
        // 验证目录路径
        if (entityDir == null || entityDir.trim().isEmpty()) {
            errors.add("实体类目录不能为空");
        }
        if (mapperDir == null || mapperDir.trim().isEmpty()) {
            errors.add("Mapper目录不能为空");
        }
        if (xmlDir == null || xmlDir.trim().isEmpty()) {
            errors.add("XML目录不能为空");
        }
        
        // 验证作者名称
        if (author == null || author.trim().isEmpty()) {
            errors.add("作者名称不能为空");
        }
        
        return errors;
    }
    
    /**
     * 验证包名格式是否正确
     */
    private boolean isValidPackageName(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) {
            return false;
        }
        
        // Java包名格式验证
        String pattern = "^[a-zA-Z_][a-zA-Z0-9_]*(?:\\.[a-zA-Z_][a-zA-Z0-9_]*)*$";
        return packageName.matches(pattern);
    }
    
    /**
     * 获取配置的字符串表示（用于调试）
     */
    @Override
    public String toString() {
        return "GeneratorConfig{" +
                "entityPackage='" + entityPackage + '\'' +
                ", mapperPackage='" + mapperPackage + '\'' +
                ", xmlPackage='" + xmlPackage + '\'' +
                ", entityDir='" + entityDir + '\'' +
                ", mapperDir='" + mapperDir + '\'' +
                ", xmlDir='" + xmlDir + '\'' +
                ", moduleName='" + moduleName + '\'' +
                ", databaseDialect=" + databaseDialect +
                ", author='" + author + '\'' +
                ", enableExample=" + enableExample +
                ", useTkMapper=" + useTkMapper +
                '}';
    }
}
