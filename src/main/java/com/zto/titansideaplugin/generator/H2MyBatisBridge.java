package com.zto.titansideaplugin.generator;

import com.zto.titansideaplugin.model.DatabaseDialect;
import com.zto.titansideaplugin.model.FieldInfo;
import com.zto.titansideaplugin.model.GeneratorConfig;
import com.zto.titansideaplugin.model.TableInfo;
import com.zto.titansideaplugin.parser.MetadataBasedDdlParser;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import org.h2.tools.RunScript;
import org.mybatis.generator.api.MyBatisGenerator;
import org.mybatis.generator.config.*;
import org.mybatis.generator.internal.DefaultShellCallback;

import java.io.StringReader;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;

/**
 * 基于 H2 内存数据库和 MyBatis Generator 的代码生成桥接器
 * 
 * 说明：H2 内存数据库在这里只作为"元数据提供者"：
 * 1. 执行 DDL 语句，建立表结构（不存储真实数据）
 * 2. 让 MBG 通过 JDBC 读取数据库元数据（表名、字段、类型等）
 * 3. MBG 基于这些元数据生成代码
 * 4. 生成完成后，内存数据库立即销毁
 * 
 * H2 是纯 Java 实现，启动极快（毫秒级），内存占用极小，用户几乎感觉不到它的存在。
 * 这是最符合 MBG 设计理念的方案，代码简单可靠。
 */
public class H2MyBatisBridge {

    private static final Logger LOG = Logger.getInstance(H2MyBatisBridge.class);
    private static final String JDBC_DRIVER = "org.h2.Driver";
    private static final String JDBC_USER = "sa";
    private static final String JDBC_PASSWORD = "";
    
    private final Project project;
    
    public H2MyBatisBridge(Project project) {
        this.project = project;
    }

    /**
     * 根据数据库方言获取 H2 连接 URL
     */
    private String getH2Url(DatabaseDialect dialect) {
        // 根据不同的数据库方言，配置 H2 的兼容模式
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
                mode = "MySQL"; // 默认使用 MySQL 模式
        }
        // 添加DATABASE_TO_UPPER=false参数，防止H2自动将列名转换为大写
        return "jdbc:h2:mem:test;MODE=" + mode + ";DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false";
    }

    /**
     * 生成代码
     */
    public List<String> generate(String ddl, GeneratorConfig config, TableInfo tableInfo) throws Exception {
        if (ddl == null || ddl.trim().isEmpty()) {
            throw new IllegalArgumentException("DDL语句不能为空");
        }
        if (config == null) {
            throw new IllegalArgumentException("生成器配置不能为空");
        }
        if (tableInfo == null) {
            throw new IllegalArgumentException("表信息不能为空");
        }
        
        LOG.info("开始生成MyBatis代码 - 表名: " + tableInfo.getTableName() + 
                ", 类名: " + tableInfo.getClassName());
        
        try {
            // 0. 先创建必要的目录（MBG 不会自动创建目录）
            createDirectoriesIfNeeded(config);
            
            // 1. 根据数据库方言初始化内存数据库并执行 DDL
            initDatabase(ddl, config.getDatabaseDialect());

            // 2. 配置 MyBatis Generator
            Configuration configuration = createConfiguration(config, tableInfo);

            // 3. 运行生成器
            List<String> warnings = new ArrayList<>();
            boolean overwrite = true;
            DefaultShellCallback callback = new DefaultShellCallback(overwrite);
            MyBatisGenerator myBatisGenerator = new MyBatisGenerator(configuration, callback, warnings);
            myBatisGenerator.generate(null);

            LOG.info("MyBatis代码生成完成，警告数量: " + warnings.size());
            return warnings;
        } catch (Exception e) {
            LOG.error("MyBatis代码生成失败: " + e.getMessage(), e);
            throw e;
        }
    }
    
    /**
     * 创建必要的目录（如果不存在）
     * MBG 需要目标目录已经存在，否则会报错
     */
    private void createDirectoriesIfNeeded(GeneratorConfig config) throws Exception {
        if (project == null) {
            return;
        }
        
        // 获取基础目录（模块目录或项目根目录）
        VirtualFile baseDir = getBaseDir(config);
        if (baseDir == null) {
            return;
        }
        
        // 创建实体类目录
        createDirectoryIfNotExists(baseDir, config.getEntityDir());
        
        // 创建 Mapper 目录
        createDirectoryIfNotExists(baseDir, config.getMapperDir());
        
        // 创建 XML 目录
        createDirectoryIfNotExists(baseDir, config.getXmlDir());
    }
    
    /**
     * 获取基础目录（模块目录或项目根目录）
     */
    private VirtualFile getBaseDir(GeneratorConfig config) {
        if (config.getModuleName() != null && !config.getModuleName().isEmpty()) {
            com.zto.titansideaplugin.util.ModuleDetector.ModuleInfo module = 
                com.zto.titansideaplugin.util.ModuleDetector.findModuleByName(project, config.getModuleName());
            if (module != null && module.getModuleDir() != null) {
                return module.getModuleDir();
            }
        }
        return project.getBaseDir();
    }
    
    /**
     * 将相对路径转换为绝对路径
     * @param baseDir 基础目录
     * @param relativePath 相对路径（如 "src/main/java"）
     * @return 绝对路径（文件系统路径）
     */
    private String getAbsolutePath(VirtualFile baseDir, String relativePath) {
        if (baseDir == null || relativePath == null || relativePath.isEmpty()) {
            throw new IllegalArgumentException("基础目录或相对路径不能为空");
        }
        
        // 如果相对路径已经是绝对路径，直接返回
        if (relativePath.startsWith("/") || (relativePath.length() > 2 && relativePath.charAt(1) == ':')) {
            return relativePath;
        }
        
        // 获取基础目录对应的文件系统路径
        // VirtualFile.getPath() 返回的是 VFS 路径，需要转换为文件系统路径
        String basePath = baseDir.getPath();
        
        // 查找目标目录（可能已经通过 createDirectoryIfNotExists 创建）
        VirtualFile targetDir = baseDir;
        String[] parts = relativePath.split("/");
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            VirtualFile child = targetDir.findChild(part);
            if (child != null) {
                targetDir = child;
            } else {
                // 如果目录不存在，使用路径拼接
                break;
            }
        }
        
        // 如果找到了目标目录，使用其路径
        if (targetDir != baseDir) {
            return targetDir.getPath();
        }
        
        // 否则拼接路径
        String absolutePath = basePath;
        if (!basePath.endsWith("/") && !relativePath.startsWith("/")) {
            absolutePath += "/";
        }
        absolutePath += relativePath;
        
        // 规范化路径（移除多余的斜杠等）
        return absolutePath.replaceAll("/+", "/");
    }
    
    /**
     * 创建目录（如果不存在）
     * 注意：这个方法在后台线程中调用，需要使用 invokeAndWait 确保在 EDT 中执行
     */
    private void createDirectoryIfNotExists(VirtualFile baseDir, String dirPath) throws Exception {
        if (baseDir == null || dirPath == null || dirPath.isEmpty()) {
            return;
        }
        
        String[] parts = dirPath.split("/");
        VirtualFile[] current = new VirtualFile[]{baseDir};
        
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            
            final String partName = part;
            final VirtualFile parent = current[0];
            
            // 在后台线程中，需要使用 invokeAndWait 切换到 EDT 线程执行 WriteAction
            ApplicationManager.getApplication().invokeAndWait(() -> {
                VirtualFile child = parent.findChild(partName);
                if (child == null) {
                    WriteAction.run(() -> {
                        try {
                            current[0] = parent.createChildDirectory(this, partName);
                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                    });
                } else {
                    current[0] = child;
                }
            });
        }
    }

    private void initDatabase(String ddl, DatabaseDialect dialect) throws Exception {
        Class.forName(JDBC_DRIVER);
        String url = getH2Url(dialect != null ? dialect : DatabaseDialect.MYSQL);
        try (Connection conn = DriverManager.getConnection(url, JDBC_USER, JDBC_PASSWORD)) {
            // 先删除可能存在的表，防止重复创建错误
            try {
                RunScript.execute(conn, new StringReader("DROP ALL OBJECTS;"));
            } catch (Exception e) {
                // 忽略
            }
            
            // 执行用户 DDL
            // 根据数据库方言清理 DDL，移除不兼容的语法
            // 使用统一的清理方法，避免代码重复
            String cleanDdl = MetadataBasedDdlParser.cleanDdlForH2(ddl, dialect != null ? dialect : DatabaseDialect.MYSQL);
            RunScript.execute(conn, new StringReader(cleanDdl));
        }
    }
    

    private Configuration createConfiguration(GeneratorConfig config, TableInfo tableInfo) {
        Configuration configuration = new Configuration();

        Context context = new Context(ModelType.FLAT);
        context.setId("H2Bridge");
        context.setTargetRuntime("MyBatis3");
        // 修改为 false，确保每个字段都有 @Column 注解
        context.addProperty("useActualColumnNames", "false");
        // 添加属性，确保生成 @Column 注解
        context.addProperty("suppressAllComments", "true");
        // 强制生成 @Column 注解
        context.addProperty("autoDelimitKeywords", "false");
        context.addProperty("beginningDelimiter", "`");
        context.addProperty("endingDelimiter", "`");
        
        // 获取基础目录（模块目录或项目根目录）
        VirtualFile baseDir = getBaseDir(config);
        if (baseDir == null) {
            throw new IllegalStateException("无法确定基础目录，请检查模块配置");
        }
        
        // 将相对路径转换为绝对路径
        String entityAbsolutePath = getAbsolutePath(baseDir, config.getEntityDir());
        String mapperAbsolutePath = getAbsolutePath(baseDir, config.getMapperDir());
        String xmlAbsolutePath = getAbsolutePath(baseDir, config.getXmlDir());
        
        // 1. JDBC 连接配置
        JDBCConnectionConfiguration jdbcConfig = new JDBCConnectionConfiguration();
        jdbcConfig.setDriverClass(JDBC_DRIVER);
        // 根据数据库方言动态设置 H2 URL
        DatabaseDialect dialect = config.getDatabaseDialect() != null ? 
            config.getDatabaseDialect() : DatabaseDialect.MYSQL;
        jdbcConfig.setConnectionURL(getH2Url(dialect));
        jdbcConfig.setUserId(JDBC_USER);
        jdbcConfig.setPassword(JDBC_PASSWORD);
        context.setJdbcConnectionConfiguration(jdbcConfig);

        // 2. Java 模型生成配置
        JavaModelGeneratorConfiguration javaModelConfig = new JavaModelGeneratorConfiguration();
        javaModelConfig.setTargetPackage(config.getEntityPackage());
        javaModelConfig.setTargetProject(entityAbsolutePath); // 使用绝对路径
        context.setJavaModelGeneratorConfiguration(javaModelConfig);

        // 3. SQL Map 生成配置
        SqlMapGeneratorConfiguration sqlMapConfig = new SqlMapGeneratorConfiguration();
        sqlMapConfig.setTargetPackage(config.getXmlPackage());
        sqlMapConfig.setTargetProject(xmlAbsolutePath); // 使用绝对路径
        context.setSqlMapGeneratorConfiguration(sqlMapConfig);

        // 4. Java Client (Mapper Interface) 生成配置
        JavaClientGeneratorConfiguration javaClientConfig = new JavaClientGeneratorConfiguration();
        javaClientConfig.setTargetPackage(config.getMapperPackage());
        javaClientConfig.setTargetProject(mapperAbsolutePath); // 使用绝对路径
        javaClientConfig.setConfigurationType("XMLMAPPER");
        context.setJavaClientGeneratorConfiguration(javaClientConfig);

        // 5. 表配置
        TableConfiguration tableConfig = new TableConfiguration(context);
        tableConfig.setTableName(tableInfo.getTableName());
        tableConfig.setDomainObjectName(tableInfo.getClassName()); // 使用解析出的类名
        
        // 确保生成 @Column 注解，即使属性名与列名相同
        tableConfig.setAllColumnDelimitingEnabled(false);
        
        // 根据是否使用 tk.mybatis 决定 Mapper 接口中是否生成方法
        if (config.isUseTkMapper()) {
            // 使用 tk.mybatis，不在 Mapper.java 中生成任何方法（继承通用Mapper）
            // 注意：必须至少启用一个 Statement，否则 MBG 会报错
            // tk.mybatis 的 MapperPlugin 会自动处理接口继承，并移除这些方法
            tableConfig.setInsertStatementEnabled(true);  // 启用一个作为触发器
            tableConfig.setSelectByPrimaryKeyStatementEnabled(false);
            tableConfig.setUpdateByPrimaryKeyStatementEnabled(false);
            tableConfig.setDeleteByPrimaryKeyStatementEnabled(false);
            
            // Example 相关配置
            if (config.isEnableExample()) {
                // 启用Example类的生成
                // 注意：必须启用这些Statement，否则Example.java类不会生成
                // 但是我们通过自定义插件（RemoveExampleXmlMethodsPlugin）
                // 来阻止这些方法在XML中生成
                tableConfig.setSelectByExampleStatementEnabled(true);
                tableConfig.setDeleteByExampleStatementEnabled(true);
                tableConfig.setCountByExampleStatementEnabled(true);
                tableConfig.setUpdateByExampleStatementEnabled(true);
            } else {
                // 不生成Example类和相关方法
                tableConfig.setSelectByExampleStatementEnabled(false);
                tableConfig.setDeleteByExampleStatementEnabled(false);
                tableConfig.setCountByExampleStatementEnabled(false);
                tableConfig.setUpdateByExampleStatementEnabled(false);
            }
        } else {
            // 使用原生 MyBatis，在 Mapper.java 和 XML 中都生成完整方法
            // 基本 CRUD 方法
            tableConfig.setInsertStatementEnabled(true);
            tableConfig.setSelectByPrimaryKeyStatementEnabled(true);
            tableConfig.setUpdateByPrimaryKeyStatementEnabled(true);
            tableConfig.setDeleteByPrimaryKeyStatementEnabled(true);
            
            // 注意：MyBatis Generator 会根据表结构自动生成以下方法：
            // - insertSelective（只插入非空字段）
            // - updateByPrimaryKeySelective（只更新非空字段）
            // - updateByPrimaryKeyWithBLOBs（如果表有 BLOB 字段）
            
            // Example 相关配置
            if (config.isEnableExample()) {
                tableConfig.setSelectByExampleStatementEnabled(true);
                tableConfig.setDeleteByExampleStatementEnabled(true);
                tableConfig.setCountByExampleStatementEnabled(true);
                tableConfig.setUpdateByExampleStatementEnabled(true);
            } else {
                tableConfig.setSelectByExampleStatementEnabled(false);
                tableConfig.setDeleteByExampleStatementEnabled(false);
                tableConfig.setCountByExampleStatementEnabled(false);
                tableConfig.setUpdateByExampleStatementEnabled(false);
            }
        }
        
        // 支持自增主键（复用上面定义的 dialect 变量）
        // 对于支持自增的数据库（MySQL、H2），显式配置 GeneratedKey
        if (dialect == DatabaseDialect.MYSQL || dialect == DatabaseDialect.H2) {
            // 从 TableInfo 中查找自增主键
            if (tableInfo.getPrimaryKeys() != null && !tableInfo.getPrimaryKeys().isEmpty()) {
                String pkName = tableInfo.getPrimaryKeys().get(0);
                // 检查该字段是否真的是自增
                FieldInfo pkField = tableInfo.getFields().stream()
                    .filter(f -> f.getColumnName().equals(pkName))
                    .findFirst()
                    .orElse(null);
                
                if (pkField != null && pkField.isAutoIncrement()) {
                    // 显式配置 GeneratedKey，确保生成的代码正确支持自增主键
                    tableConfig.setGeneratedKey(new GeneratedKey(pkName, "JDBC", true, null));
                }
            }
        }
        
        context.addTableConfiguration(tableConfig);
        
        // 6. 插件配置
        
        // 序列化插件
        PluginConfiguration serializablePlugin = new PluginConfiguration();
        serializablePlugin.setConfigurationType("org.mybatis.generator.plugins.SerializablePlugin");
        context.addPluginConfiguration(serializablePlugin);
        
        // 根据配置决定是否使用 tk.mybatis
        if (config.isUseTkMapper()) {
            // 使用 tk.mybatis 通用 Mapper
            LOG.info("使用 tk.mybatis 通用Mapper");
            
            PluginConfiguration mapperPlugin = new PluginConfiguration();
            mapperPlugin.setConfigurationType("tk.mybatis.mapper.generator.MapperPlugin");
            mapperPlugin.addProperty("mappers", "tk.mybatis.mapper.common.Mapper");
            context.addPluginConfiguration(mapperPlugin);
            
            // 添加自定义插件来强制生成 @Column 注解
            PluginConfiguration forceColumnPlugin = new PluginConfiguration();
            forceColumnPlugin.setConfigurationType("com.zto.titansideaplugin.generator.ForceColumnPlugin");
            context.addPluginConfiguration(forceColumnPlugin);
            
            // 添加插件来移除 Mapper.java 和 XML 中的方法
            // 因为 tk.mybatis 已经通过继承提供了这些方法
            PluginConfiguration removeMethodsPlugin = new PluginConfiguration();
            removeMethodsPlugin.setConfigurationType("com.zto.titansideaplugin.generator.RemoveExampleXmlMethodsPlugin");
            removeMethodsPlugin.addProperty("removeBasicMethods", "true"); // 总是移除基本 CRUD 方法
            // 根据是否勾选 Example 来决定是否移除 Example 方法
            if (config.isEnableExample()) {
                // 勾选了 Example，移除 Example 方法（因为 tk.mybatis 已经提供）
                removeMethodsPlugin.addProperty("removeExampleMethods", "true");
            } else {
                // 没勾选 Example，不移除（但也不会生成，因为 Statement 没启用）
                removeMethodsPlugin.addProperty("removeExampleMethods", "false");
            }
            context.addPluginConfiguration(removeMethodsPlugin);
        } else {
            // 使用原生 MyBatis，不继承Mapper，在XML中生成所有方法
            LOG.info("使用原生MyBatis，在Mapper和XML中生成完整方法");
            // 不需要额外的插件
        }
        
        // 注释配置 (使用默认注释，或者实现自定义 CommentGenerator)
        CommentGeneratorConfiguration commentConfig = new CommentGeneratorConfiguration();
        commentConfig.addProperty("suppressAllComments", "true"); // 暂时禁止注释，避免日期变动
        commentConfig.addProperty("suppressDate", "true");
        context.setCommentGeneratorConfiguration(commentConfig);

        configuration.addContext(context);
        return configuration;
    }
}

