package com.zto.titansideaplugin.ui;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.ui.components.JBScrollPane;
import com.zto.titansideaplugin.generator.H2MyBatisBridge;
import com.zto.titansideaplugin.model.DatabaseDialect;
import com.zto.titansideaplugin.model.FieldInfo;
import com.zto.titansideaplugin.model.GeneratorConfig;
import com.zto.titansideaplugin.model.TableInfo;
import com.zto.titansideaplugin.parser.DdlParser;
import com.zto.titansideaplugin.parser.MetadataBasedDdlParser;
import com.zto.titansideaplugin.service.ConfigPersistenceService;
import com.zto.titansideaplugin.util.ModuleDetector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ItemEvent;
import java.util.List;

/**
 * 代码生成器对话框
 */
public class GeneratorDialog extends DialogWrapper {
    
    private static final Logger LOG = Logger.getInstance(GeneratorDialog.class);
    
    private final Project project;
    private final ConfigPersistenceService configService;
    
    private JTextArea ddlTextArea;
    private JComboBox<String> moduleComboBox;
    private JComboBox<DatabaseDialect> databaseDialectComboBox;
    private JTextField entityPackageField;
    private JTextField mapperPackageField;
    private JTextField xmlPackageField;
    private JTextField entityDirField;
    private JTextField mapperDirField;
    private JTextField xmlDirField;
    private JTextField authorField;
    private JCheckBox enableExampleCheckBox; // Example生成开关
    private JCheckBox useTkMapperCheckBox; // tk.mybatis开关
    private JLabel tkMapperWarningLabel; // tk.mybatis警告标签
    private FieldEditorTable fieldEditorTable;
    private JTabbedPane tabbedPane; // 选项卡面板，用于切换选项卡
    
    private TableInfo currentTableInfo;
    private GeneratorConfig currentConfig;
    private List<ModuleDetector.ModuleInfo> availableModules;
    
    private String initialSelectedModuleName; // 保存初始选中的模块名
    
    public GeneratorDialog(@Nullable Project project) {
        this(project, null);
    }
    
    public GeneratorDialog(@Nullable Project project, @Nullable String selectedModuleName) {
        super(project);
        this.project = project;
        this.configService = project != null ? ConfigPersistenceService.getInstance(project) : null;
        this.initialSelectedModuleName = selectedModuleName;
        setTitle("MyBatis 代码生成器");
        init();
        
        // 加载保存的配置
        loadPersistedConfig();
    }
    
    @Override
    public Dimension getPreferredSize() {
        Dimension size = super.getPreferredSize();
        if (size != null) {
            // 宽度放大一倍
            return new Dimension((int)(size.width * 2), size.height);
        }
        return new Dimension(1200, 800); // 默认大小
    }
    
    @Override
    protected @Nullable JComponent createCenterPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout());
        
        // 创建选项卡面板
        tabbedPane = new JTabbedPane();
        
        // 配置信息选项卡（包含配置和 DDL 输入）
        tabbedPane.addTab("配置信息", createDdlInputPanel());
        
        // 字段编辑选项卡（解析后显示）
        tabbedPane.addTab("字段编辑", createFieldEditorPanel());
        
        mainPanel.add(tabbedPane, BorderLayout.CENTER);
        
        // 添加按钮面板
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        
        // 解析DDL按钮
        JButton parseButton = new JButton("解析 DDL");
        parseButton.addActionListener(e -> parseDdl());
        buttonPanel.add(parseButton);
        
        mainPanel.add(buttonPanel, BorderLayout.SOUTH);
        
        return mainPanel;
    }
    
    /**
     * 创建 DDL 输入面板（包含配置信息）
     */
    private JComponent createDdlInputPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout());
        
        // 创建配置面板（放在上方）
        JPanel configPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        
        // 第一行：数据库方言和目标模块
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 1;
        gbc.weightx = 0;
        configPanel.add(new JLabel("数据库方言:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        databaseDialectComboBox = new JComboBox<>(DatabaseDialect.values());
        databaseDialectComboBox.setSelectedItem(DatabaseDialect.MYSQL);
        configPanel.add(databaseDialectComboBox, gbc);
        
        gbc.gridx = 2;
        gbc.weightx = 0;
        configPanel.add(new JLabel("目标模块:"), gbc);
        gbc.gridx = 3;
        gbc.weightx = 1;
        availableModules = ModuleDetector.getModules(project);
        String[] moduleNames = new String[availableModules.size() + 1];
        moduleNames[0] = "项目根目录";
        for (int i = 0; i < availableModules.size(); i++) {
            moduleNames[i + 1] = availableModules.get(i).getName();
        }
        moduleComboBox = new JComboBox<>(moduleNames);
        moduleComboBox.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) {
                updateModuleHint();
            }
        });
        
        // 如果传入了选中的模块名，设置到下拉框
        if (initialSelectedModuleName != null) {
            for (int i = 0; i < moduleComboBox.getItemCount(); i++) {
                String item = (String) moduleComboBox.getItemAt(i);
                if (initialSelectedModuleName.equals(item)) {
                    moduleComboBox.setSelectedIndex(i);
                    break;
                }
            }
        }
        
        configPanel.add(moduleComboBox, gbc);
        
        // 第二行：实体类包名和 Mapper 包名
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        configPanel.add(new JLabel("实体类包名:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        entityPackageField = new JTextField(40);
        configPanel.add(entityPackageField, gbc);
        
        gbc.gridx = 2;
        gbc.weightx = 0;
        configPanel.add(new JLabel("Mapper 包名:"), gbc);
        gbc.gridx = 3;
        gbc.weightx = 1;
        mapperPackageField = new JTextField(40);
        configPanel.add(mapperPackageField, gbc);
        
        // 第三行：XML 包名和实体类目录
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.weightx = 0;
        configPanel.add(new JLabel("XML 包名:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        xmlPackageField = new JTextField(40);
        configPanel.add(xmlPackageField, gbc);
        
        gbc.gridx = 2;
        gbc.weightx = 0;
        configPanel.add(new JLabel("实体类目录:"), gbc);
        gbc.gridx = 3;
        gbc.weightx = 1;
        entityDirField = new JTextField(40);
        configPanel.add(entityDirField, gbc);
        
        // 第四行：Mapper 目录和 XML 目录
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.weightx = 0;
        configPanel.add(new JLabel("Mapper 目录:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        mapperDirField = new JTextField(40);
        configPanel.add(mapperDirField, gbc);
        
        gbc.gridx = 2;
        gbc.weightx = 0;
        configPanel.add(new JLabel("XML 目录:"), gbc);
        gbc.gridx = 3;
        gbc.weightx = 1;
        xmlDirField = new JTextField(40);
        configPanel.add(xmlDirField, gbc);
        
        // 第五行：作者
        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.weightx = 0;
        configPanel.add(new JLabel("作者:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        authorField = new JTextField(40);
        configPanel.add(authorField, gbc);
        
        // 第六行：Example生成开关
        gbc.gridx = 0;
        gbc.gridy = 5;
        gbc.weightx = 0;
        configPanel.add(new JLabel("生成Example类:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        enableExampleCheckBox = new JCheckBox("启用Example类生成（不推荐）");
        configPanel.add(enableExampleCheckBox, gbc);
        
        // 第七行：tk.mybatis开关（带条件显示的警告）
        gbc.gridx = 0;
        gbc.gridy = 6;
        gbc.weightx = 0;
        configPanel.add(new JLabel("使用tk.mybatis:"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        
        // 创建一个面板来容纳复选框和警告
        JPanel tkMapperPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        useTkMapperCheckBox = new JCheckBox("启用tk.mybatis通用Mapper");
        useTkMapperCheckBox.setSelected(true); // 默认勾选（保持当前行为）
        
        tkMapperWarningLabel = new JLabel("<html><font color='red'>请验证OffsetDateTime类型兼容性！！！</font></html>");
        tkMapperWarningLabel.setVisible(true); // 默认显示（因为默认勾选）
        
        tkMapperPanel.add(useTkMapperCheckBox);
        tkMapperPanel.add(Box.createHorizontalStrut(10)); // 10px间隔
        tkMapperPanel.add(tkMapperWarningLabel);
        
        // 监听复选框状态，动态显示/隐藏警告
        useTkMapperCheckBox.addItemListener(e -> {
            tkMapperWarningLabel.setVisible(useTkMapperCheckBox.isSelected());
        });
        
        useTkMapperCheckBox.setToolTipText("使用tk.mybatis通用Mapper，注意与OffsetDateTime等Java 8+类型的兼容性");
        configPanel.add(tkMapperPanel, gbc);
        
        mainPanel.add(configPanel, BorderLayout.NORTH);
        
        // DDL 输入区域（放在下方）
        JPanel ddlPanel = new JPanel(new BorderLayout());
        
        JLabel label = new JLabel("请输入 DDL 建表语句：");
        ddlPanel.add(label, BorderLayout.NORTH);
        
        ddlTextArea = new JTextArea(20, 120); // 宽度放大一倍（从 60 改为 120）
        ddlTextArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        ddlTextArea.setLineWrap(true);
        ddlTextArea.setWrapStyleWord(true);
        
        // 添加示例 DDL
        String exampleDdl = "CREATE TABLE `user` (\n" +
                "  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',\n" +
                "  `username` VARCHAR(50) NOT NULL COMMENT '用户名',\n" +
                "  `email` VARCHAR(100) COMMENT '邮箱',\n" +
                "  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',\n" +
                "  PRIMARY KEY (`id`)\n" +
                ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';";
        ddlTextArea.setText(exampleDdl);
        
        JBScrollPane scrollPane = new JBScrollPane(ddlTextArea);
        ddlPanel.add(scrollPane, BorderLayout.CENTER);
        
        mainPanel.add(ddlPanel, BorderLayout.CENTER);
        
        return mainPanel;
    }
    
    
    /**
     * 创建字段编辑面板
     */
    private JComponent createFieldEditorPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        
        JLabel label = new JLabel("字段信息（解析 DDL 后可编辑 Java Type 和 Property Name）:");
        panel.add(label, BorderLayout.NORTH);
        
        // 创建空表格（解析后更新）
        fieldEditorTable = new FieldEditorTable(new java.util.ArrayList<>());
        JBScrollPane scrollPane = new JBScrollPane(fieldEditorTable);
        panel.add(scrollPane, BorderLayout.CENTER);
        
        return panel;
    }
    
    /**
     * 解析 DDL
     * 使用基于 JDBC 元数据的解析器，更准确可靠
     */
    private void parseDdl() {
        String ddl = ddlTextArea.getText();
        if (ddl == null || ddl.trim().isEmpty()) {
            JOptionPane.showMessageDialog(getContentPanel(), 
                "请输入 DDL 建表语句", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        // 使用基于元数据的解析器（更准确可靠）
        MetadataBasedDdlParser parser = new MetadataBasedDdlParser();
        // 设置数据库方言
        DatabaseDialect selectedDialect = (DatabaseDialect) databaseDialectComboBox.getSelectedItem();
        if (selectedDialect != null) {
            parser.setDialect(selectedDialect);
        }
        
        TableInfo tableInfo = parser.parse(ddl);
        
        if (tableInfo == null) {
            JOptionPane.showMessageDialog(getContentPanel(), 
                "DDL 解析失败，请检查 DDL 语句格式", "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        currentTableInfo = tableInfo;
        
        // 更新字段编辑表格
        if (fieldEditorTable != null) {
            fieldEditorTable.updateFields(tableInfo.getFields());
        }
        
        // 显示成功消息
        JOptionPane.showMessageDialog(getContentPanel(), 
            "DDL 解析成功！\n表名: " + tableInfo.getTableName() + 
            "\n类名: " + tableInfo.getClassName() + 
            "\n字段数: " + tableInfo.getFields().size() + 
            "\n\n请在\"字段编辑\"选项卡中检查和修改字段信息", 
            "成功", JOptionPane.INFORMATION_MESSAGE);
        
        // 自动切换到字段编辑选项卡（索引为 1）
        if (tabbedPane != null && tabbedPane.getTabCount() > 1) {
            tabbedPane.setSelectedIndex(1);
        }
    }
    
    /**
     * 更新模块提示
     */
    private void updateModuleHint() {
        String selected = (String) moduleComboBox.getSelectedItem();
        if (selected != null && !selected.equals("项目根目录") && !availableModules.isEmpty()) {
            // 可以在这里添加一些提示信息
        }
    }
    
    /**
     * 获取配置
     */
    private GeneratorConfig getConfig() {
        GeneratorConfig config = new GeneratorConfig();
        
        // 设置模块名称
        String selectedModule = (String) moduleComboBox.getSelectedItem();
        if (selectedModule != null && !selectedModule.equals("项目根目录")) {
            config.setModuleName(selectedModule);
        } else {
            config.setModuleName(null);
        }
        
        // 设置数据库方言
        DatabaseDialect selectedDialect = (DatabaseDialect) databaseDialectComboBox.getSelectedItem();
        if (selectedDialect != null) {
            config.setDatabaseDialect(selectedDialect);
        }
        
        config.setEntityPackage(entityPackageField.getText().trim());
        config.setMapperPackage(mapperPackageField.getText().trim());
        config.setXmlPackage(xmlPackageField.getText().trim());
        config.setEntityDir(entityDirField.getText().trim());
        config.setMapperDir(mapperDirField.getText().trim());
        config.setXmlDir(xmlDirField.getText().trim());
        config.setAuthor(authorField.getText().trim());
        config.setEnableExample(enableExampleCheckBox.isSelected());
        config.setUseTkMapper(useTkMapperCheckBox.isSelected());
        return config;
    }
    
    /**
     * 验证配置是否有效
     */
    private boolean validateConfig(GeneratorConfig config) {
        List<String> errors = config.validate();
        
        if (!errors.isEmpty()) {
            String errorMessage = "配置验证失败：\n" + String.join("\n", errors);
            JOptionPane.showMessageDialog(getContentPanel(), errorMessage, "配置错误", JOptionPane.ERROR_MESSAGE);
            return false;
        }
        
        return true;
    }
    
    @Override
    protected Action[] createActions() {
        Action generateAction = new AbstractAction("生成代码") {
            @Override
            public void actionPerformed(ActionEvent e) {
                generateCode();
            }
        };
        generateAction.putValue(DialogWrapper.DEFAULT_ACTION, true);
        
        return new Action[]{
            generateAction,
            getCancelAction()
        };
    }
    
    /**
     * 生成代码
     */
    private void generateCode() {
        if (currentTableInfo == null) {
            JOptionPane.showMessageDialog(getContentPanel(), 
                "请先解析 DDL 语句", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        // 获取并验证配置
        GeneratorConfig config = getConfig();
        if (!validateConfig(config)) {
            return; // 验证失败，不继续执行
        }
        
        currentConfig = config;
        
        // 从字段编辑表格获取更新后的字段
        if (fieldEditorTable != null) {
            List<FieldInfo> updatedFields = fieldEditorTable.getFields();
            currentTableInfo.setFields(updatedFields);
        }
        
        // 显示进度条
        ProgressManager.getInstance().run(new Task.Backgroundable(project, "正在生成代码...", false) {
            @Override
            public void run(@NotNull ProgressIndicator indicator) {
                try {
                    // 使用 H2MyBatisBridge 生成代码
                    H2MyBatisBridge bridge = new H2MyBatisBridge(project);
                    List<String> warnings = bridge.generate(ddlTextArea.getText(), currentConfig, currentTableInfo);
                    
                    ApplicationManager.getApplication().invokeLater(() -> {
                        // 生成成功后保存配置
                        saveCurrentConfig();
                        
                        StringBuilder msg = new StringBuilder("代码生成成功！\n");
                        if (!warnings.isEmpty()) {
                            msg.append("\n警告信息：\n");
                            for (String warning : warnings) {
                                msg.append("- ").append(warning).append("\n");
                            }
                        }
                        JOptionPane.showMessageDialog(getContentPanel(), 
                            msg.toString(), "成功", JOptionPane.INFORMATION_MESSAGE);
                        close(OK_EXIT_CODE);
                    });
                } catch (Exception e) {
                    ApplicationManager.getApplication().invokeLater(() -> {
                        JOptionPane.showMessageDialog(getContentPanel(), 
                            "代码生成失败: " + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
                        e.printStackTrace();
                    });
                }
            }
        });
    }
    
    /**
     * 加载持久化的配置
     */
    private void loadPersistedConfig() {
        if (configService == null) {
            setDefaultValues();
            return;
        }
        
        try {
            GeneratorConfig savedConfig = configService.loadConfig();
            
            // 设置界面字段值
            entityPackageField.setText(savedConfig.getEntityPackage());
            mapperPackageField.setText(savedConfig.getMapperPackage());
            xmlPackageField.setText(savedConfig.getXmlPackage());
            entityDirField.setText(savedConfig.getEntityDir());
            mapperDirField.setText(savedConfig.getMapperDir());
            xmlDirField.setText(savedConfig.getXmlDir());
            authorField.setText(savedConfig.getAuthor());
            enableExampleCheckBox.setSelected(savedConfig.isEnableExample());
            useTkMapperCheckBox.setSelected(savedConfig.isUseTkMapper());
            // 同步更新警告标签显示状态
            tkMapperWarningLabel.setVisible(savedConfig.isUseTkMapper());
            
            if (savedConfig.getDatabaseDialect() != null) {
                databaseDialectComboBox.setSelectedItem(savedConfig.getDatabaseDialect());
            }
            
            // 如果有保存的模块名且当前没有指定模块，使用保存的模块
            if (initialSelectedModuleName == null && savedConfig.getModuleName() != null) {
                for (int i = 0; i < moduleComboBox.getItemCount(); i++) {
                    String item = (String) moduleComboBox.getItemAt(i);
                    if (savedConfig.getModuleName().equals(item)) {
                        moduleComboBox.setSelectedIndex(i);
                        break;
                    }
                }
            }
            
            // 加载上次使用的DDL（如果有）
            if (configService.getState().lastUsedDdl != null && 
                !configService.getState().lastUsedDdl.trim().isEmpty()) {
                ddlTextArea.setText(configService.getState().lastUsedDdl);
            } else {
                setDefaultDdlExample();
            }
            
        } catch (Exception e) {
            // 如果加载失败，使用默认值
            setDefaultValues();
        }
    }
    
    /**
     * 设置默认值
     */
    private void setDefaultValues() {
        entityPackageField.setText("com.example.entity");
        mapperPackageField.setText("com.example.mapper");
        xmlPackageField.setText("mapper");
        entityDirField.setText("src/main/java");
        mapperDirField.setText("src/main/java");
        xmlDirField.setText("src/main/resources");
        authorField.setText("Generator");
        enableExampleCheckBox.setSelected(false);
        useTkMapperCheckBox.setSelected(true); // 默认使用tk.mybatis
        tkMapperWarningLabel.setVisible(true); // 默认显示警告
        databaseDialectComboBox.setSelectedItem(DatabaseDialect.MYSQL);
        setDefaultDdlExample();
    }
    
    /**
     * 设置默认的DDL示例
     */
    private void setDefaultDdlExample() {
        String exampleDdl = "CREATE TABLE `user` (\n" +
                "  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',\n" +
                "  `username` VARCHAR(50) NOT NULL COMMENT '用户名',\n" +
                "  `email` VARCHAR(100) COMMENT '邮箱',\n" +
                "  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',\n" +
                "  PRIMARY KEY (`id`)\n" +
                ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';";
        ddlTextArea.setText(exampleDdl);
    }
    
    
    /**
     * 保存当前配置
     */
    private void saveCurrentConfig() {
        if (configService == null) {
            return;
        }
        
        try {
            GeneratorConfig config = getConfig();
            configService.saveConfig(config);
            
            // 同时保存当前的DDL
            String currentDdl = ddlTextArea.getText();
            if (currentDdl != null && !currentDdl.trim().isEmpty()) {
                configService.getState().lastUsedDdl = currentDdl;
            }
            
            LOG.info("用户配置已保存");
        } catch (Exception e) {
            // 保存失败时记录日志，但不影响用户操作
            LOG.warn("保存配置失败: " + e.getMessage(), e);
        }
    }
    
    
    @Override
    protected void doOKAction() {
        // 在关闭对话框前保存配置
        saveCurrentConfig();
        super.doOKAction();
    }
}
