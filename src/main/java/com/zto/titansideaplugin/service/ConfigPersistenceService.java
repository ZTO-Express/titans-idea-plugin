package com.zto.titansideaplugin.service;

import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.util.xmlb.XmlSerializerUtil;
import com.zto.titansideaplugin.model.DatabaseDialect;
import com.zto.titansideaplugin.model.GeneratorConfig;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 配置持久化服务
 * 
 * 使用IntelliJ IDEA的PersistentStateComponent机制来持久化用户配置
 * 配置会自动保存到项目的.idea目录中
 * 
 * @author Generator
 * @since 1.0.0
 */
@Service(Service.Level.PROJECT)
@State(
    name = "TitansMyBatisGeneratorConfig",
    storages = @Storage("titans-mybatis-generator.xml")
)
public final class ConfigPersistenceService implements PersistentStateComponent<ConfigPersistenceService.State> {
    
    private static final Logger LOG = Logger.getInstance(ConfigPersistenceService.class);
    
    private State state = new State();
    
    /**
     * 获取服务实例
     */
    @NotNull
    public static ConfigPersistenceService getInstance(@NotNull Project project) {
        return project.getService(ConfigPersistenceService.class);
    }
    
    @Override
    @Nullable
    public State getState() {
        return state;
    }
    
    @Override
    public void loadState(@NotNull State state) {
        XmlSerializerUtil.copyBean(state, this.state);
    }
    
    /**
     * 保存配置
     */
    public void saveConfig(@NotNull GeneratorConfig config) {
        try {
            state.entityPackage = config.getEntityPackage();
            state.mapperPackage = config.getMapperPackage();
            state.xmlPackage = config.getXmlPackage();
            state.entityDir = config.getEntityDir();
            state.mapperDir = config.getMapperDir();
            state.xmlDir = config.getXmlDir();
            state.author = config.getAuthor();
            state.enableExample = config.isEnableExample();
            state.useTkMapper = config.isUseTkMapper();
            state.databaseDialect = config.getDatabaseDialect() != null ? 
                config.getDatabaseDialect().name() : DatabaseDialect.MYSQL.name();
            state.moduleName = config.getModuleName();
            
            LOG.info("Configuration saved successfully");
        } catch (Exception e) {
            LOG.error("Failed to save configuration", e);
        }
    }
    
    /**
     * 加载配置
     */
    @NotNull
    public GeneratorConfig loadConfig() {
        GeneratorConfig config = new GeneratorConfig();
        
        try {
            if (state.entityPackage != null) {
                config.setEntityPackage(state.entityPackage);
            }
            if (state.mapperPackage != null) {
                config.setMapperPackage(state.mapperPackage);
            }
            if (state.xmlPackage != null) {
                config.setXmlPackage(state.xmlPackage);
            }
            if (state.entityDir != null) {
                config.setEntityDir(state.entityDir);
            }
            if (state.mapperDir != null) {
                config.setMapperDir(state.mapperDir);
            }
            if (state.xmlDir != null) {
                config.setXmlDir(state.xmlDir);
            }
            if (state.author != null) {
                config.setAuthor(state.author);
            }
            config.setEnableExample(state.enableExample);
            config.setUseTkMapper(state.useTkMapper);
            
            if (state.databaseDialect != null) {
                try {
                    config.setDatabaseDialect(DatabaseDialect.valueOf(state.databaseDialect));
                } catch (IllegalArgumentException e) {
                    LOG.warn("Invalid database dialect: " + state.databaseDialect + ", using default");
                    config.setDatabaseDialect(DatabaseDialect.MYSQL);
                }
            }
            
            config.setModuleName(state.moduleName);
            
            LOG.info("Configuration loaded successfully");
        } catch (Exception e) {
            LOG.error("Failed to load configuration, using defaults", e);
        }
        
        return config;
    }
    
    /**
     * 重置配置为默认值
     */
    public void resetToDefaults() {
        state = new State();
        LOG.info("Configuration reset to defaults");
    }
    
    /**
     * 检查是否有保存的配置
     */
    public boolean hasPersistedConfig() {
        return state.entityPackage != null || 
               state.mapperPackage != null || 
               state.xmlPackage != null;
    }
    
    
    /**
     * 持久化状态类
     * 
     * 注意：这个类的所有字段都必须是public的，这是IntelliJ IDEA的要求
     * XmlSerializerUtil需要直接访问字段进行序列化/反序列化
     */
    public static class State {
        // 包名配置
        public String entityPackage = "com.example.entity";
        public String mapperPackage = "com.example.mapper";
        public String xmlPackage = "mapper";
        
        // 目录配置
        public String entityDir = "src/main/java";
        public String mapperDir = "src/main/java";
        public String xmlDir = "src/main/resources";
        
        // 其他配置
        public String author = "Generator";
        public boolean enableExample = false;
        public boolean useTkMapper = true; // 默认使用tk.mybatis
        public String databaseDialect = DatabaseDialect.MYSQL.name();
        public String moduleName;
        
        // 最后使用的DDL（可选，用于快速重用）
        public String lastUsedDdl;
    }
}
