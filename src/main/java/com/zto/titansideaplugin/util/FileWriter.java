package com.zto.titansideaplugin.util;

import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.zto.titansideaplugin.model.GeneratorConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 文件写入工具类
 */
public class FileWriter {
    
    private final Project project;
    
    public FileWriter(Project project) {
        this.project = project;
    }
    
    /**
     * 获取基础目录（模块目录或项目根目录）
     */
    private VirtualFile getBaseDir(GeneratorConfig config) {
        if (config.getModuleName() != null && !config.getModuleName().isEmpty()) {
            ModuleDetector.ModuleInfo module = ModuleDetector.findModuleByName(project, config.getModuleName());
            if (module != null && module.getModuleDir() != null) {
                return module.getModuleDir();
            }
        }
        return project.getBaseDir();
    }
    
    /**
     * 写入实体类文件
     */
    public String writeEntity(String className, String content, GeneratorConfig config) throws IOException {
        String packagePath = config.getEntityPackage().replace(".", "/");
        String dirPath = config.getEntityDir() + "/" + packagePath;
        
        VirtualFile baseDir = getBaseDir(config);
        VirtualFile targetDir = createDirectoryIfNotExists(baseDir, dirPath);
        VirtualFile file = createFileIfNotExists(targetDir, className + ".java", content);
        
        return file.getPath();
    }
    
    /**
     * 写入 Mapper 文件
     */
    public String writeMapper(String mapperName, String content, GeneratorConfig config) throws IOException {
        String packagePath = config.getMapperPackage().replace(".", "/");
        String dirPath = config.getMapperDir() + "/" + packagePath;
        
        VirtualFile baseDir = getBaseDir(config);
        VirtualFile targetDir = createDirectoryIfNotExists(baseDir, dirPath);
        VirtualFile file = createFileIfNotExists(targetDir, mapperName + ".java", content);
        
        return file.getPath();
    }
    
    /**
     * 写入 XML 文件
     */
    public String writeXml(String mapperName, String content, GeneratorConfig config) throws IOException {
        String dirPath = config.getXmlDir();
        
        VirtualFile baseDir = getBaseDir(config);
        VirtualFile targetDir = createDirectoryIfNotExists(baseDir, dirPath);
        VirtualFile file = createFileIfNotExists(targetDir, mapperName + ".xml", content);
        
        return file.getPath();
    }
    
    /**
     * 创建目录（如果不存在）
     */
    private VirtualFile createDirectoryIfNotExists(VirtualFile baseDir, String dirPath) throws IOException {
        String[] parts = dirPath.split("/");
        VirtualFile current = baseDir;
        
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            
            VirtualFile child = current.findChild(part);
            if (child == null) {
                final VirtualFile parent = current;
                current = WriteAction.compute(() -> {
                    try {
                        return parent.createChildDirectory(this, part);
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                });
            } else {
                current = child;
            }
        }
        
        return current;
    }
    
    /**
     * 创建文件（如果不存在）
     */
    private VirtualFile createFileIfNotExists(VirtualFile parent, String fileName, String content) throws IOException {
        VirtualFile file = parent.findChild(fileName);
        if (file == null) {
            file = WriteAction.compute(() -> parent.createChildData(this, fileName));
        }
        
        final VirtualFile finalFile = file;
        WriteAction.run(() -> {
            try {
                finalFile.setBinaryContent(content.getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
        
        return file;
    }
}

