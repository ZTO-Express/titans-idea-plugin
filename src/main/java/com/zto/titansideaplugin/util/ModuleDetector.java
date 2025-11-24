package com.zto.titansideaplugin.util;

import com.intellij.openapi.module.Module;
import com.intellij.openapi.module.ModuleManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.roots.ModuleRootManager;
import com.intellij.openapi.vfs.VirtualFile;

import java.util.ArrayList;
import java.util.List;

/**
 * 模块检测工具类
 */
public class ModuleDetector {
    
    /**
     * 获取项目中的所有模块
     */
    public static List<ModuleInfo> getModules(Project project) {
        List<ModuleInfo> modules = new ArrayList<>();
        
        if (project == null) {
            return modules;
        }
        
        try {
            Module[] allModules = ModuleManager.getInstance(project).getModules();
            VirtualFile baseDir = project.getBaseDir();
            
            for (Module module : allModules) {
                // 方法1: 尝试从 ModuleRootManager 获取内容根目录（最可靠的方法）
                VirtualFile moduleDir = null;
                try {
                    ModuleRootManager rootManager = ModuleRootManager.getInstance(module);
                    VirtualFile[] contentRoots = rootManager.getContentRoots();
                    if (contentRoots != null && contentRoots.length > 0) {
                        // 通常第一个内容根就是模块目录
                        moduleDir = contentRoots[0];
                    }
                } catch (Exception e) {
                    // 如果获取失败，继续尝试其他方法
                }
                
                // 方法2: 如果方法1失败，尝试从 moduleFile 获取
                if (moduleDir == null) {
                    VirtualFile moduleFile = module.getModuleFile();
                    if (moduleFile != null) {
                        moduleDir = moduleFile.getParent();
                    }
                }
                
                // 方法3: 如果前两种方法都失败，尝试从模块名称推断路径
                if (moduleDir == null && baseDir != null) {
                    // 对于 Maven 多模块项目，子模块通常在项目根目录下
                    // 尝试查找与模块名称相同的目录
                    String moduleName = module.getName();
                    VirtualFile candidateDir = baseDir.findChild(moduleName);
                    if (candidateDir != null && candidateDir.isDirectory() && isValidModule(candidateDir)) {
                        moduleDir = candidateDir;
                    }
                }
                
                if (moduleDir == null) {
                    // 无法确定模块目录，跳过
                    continue;
                }
                
                // 过滤掉项目根目录本身（如果模块目录就是项目根目录）
                if (baseDir != null && moduleDir.equals(baseDir)) {
                    // 这是根模块，跳过
                    continue;
                }
                
                // 检查是否是有效的模块目录（有 pom.xml 或 build.gradle）
                if (isValidModule(moduleDir)) {
                    modules.add(new ModuleInfo(module.getName(), moduleDir));
                }
            }
        } catch (Exception e) {
            // 如果出错，返回空列表
            e.printStackTrace();
        }
        
        return modules;
    }
    
    /**
     * 检查是否是有效的模块目录
     */
    private static boolean isValidModule(VirtualFile moduleDir) {
        if (moduleDir == null) {
            return false;
        }
        
        // 检查是否有 pom.xml（Maven）或 build.gradle（Gradle）
        VirtualFile pomFile = moduleDir.findChild("pom.xml");
        VirtualFile gradleFile = moduleDir.findChild("build.gradle");
        VirtualFile gradleKtsFile = moduleDir.findChild("build.gradle.kts");
        
        return pomFile != null || gradleFile != null || gradleKtsFile != null;
    }
    
    /**
     * 根据模块名称查找模块
     */
    public static ModuleInfo findModuleByName(Project project, String moduleName) {
        if (moduleName == null || moduleName.isEmpty()) {
            return null;
        }
        
        List<ModuleInfo> modules = getModules(project);
        for (ModuleInfo module : modules) {
            if (module.getName().equals(moduleName)) {
                return module;
            }
        }
        
        return null;
    }
    
    /**
     * 获取当前选中的模块（如果有）
     */
    public static ModuleInfo getCurrentModule(Project project) {
        if (project == null) {
            return null;
        }
        
        // 尝试从项目结构中获取当前模块
        // 这里简化处理，返回第一个模块或 null
        List<ModuleInfo> modules = getModules(project);
        return modules.isEmpty() ? null : modules.get(0);
    }
    
    /**
     * 模块信息
     */
    public static class ModuleInfo {
        private final String name;
        private final VirtualFile moduleDir;
        
        public ModuleInfo(String name, VirtualFile moduleDir) {
            this.name = name;
            this.moduleDir = moduleDir;
        }
        
        public String getName() {
            return name;
        }
        
        public VirtualFile getModuleDir() {
            return moduleDir;
        }
        
        @Override
        public String toString() {
            return name;
        }
    }
}

