package com.zto.titansideaplugin.action;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.module.ModuleUtil;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiElement;
import com.zto.titansideaplugin.ui.GeneratorDialog;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * MyBatis Generator Action
 * 
 * @author Generator
 * @since 1.0.0
 */
public class MyBatisGeneratorAction extends AnAction {
    
    private static final Logger LOG = Logger.getInstance(MyBatisGeneratorAction.class);
    
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) {
            LOG.warn("Project is null, cannot open generator dialog");
            return;
        }
        
        try {
            String selectedModuleName = detectSelectedModule(e, project);
            
            // 打开生成器对话框，传入选中的模块名
            GeneratorDialog dialog = new GeneratorDialog(project, selectedModuleName);
            dialog.show();
        } catch (Exception ex) {
            LOG.error("Failed to open generator dialog", ex);
        }
    }
    
    /**
     * 检测当前选中的模块
     * 
     * @param e AnActionEvent
     * @param project 项目实例
     * @return 选中的模块名称，如果未检测到则返回null
     */
    @Nullable
    private String detectSelectedModule(@NotNull AnActionEvent e, @NotNull Project project) {
        // 方法1: 从选中的文件获取模块
        VirtualFile selectedFile = e.getData(CommonDataKeys.VIRTUAL_FILE);
        if (selectedFile != null) {
            Module module = ModuleUtil.findModuleForFile(selectedFile, project);
            if (module != null) {
                LOG.info("Detected module from selected file: " + module.getName());
                return module.getName();
            }
        }
        
        // 方法2: 从 PSI 元素获取模块（如果文件是 Java 文件）
        PsiElement psiElement = e.getData(CommonDataKeys.PSI_ELEMENT);
        if (psiElement != null && psiElement.getContainingFile() != null) {
            VirtualFile file = psiElement.getContainingFile().getVirtualFile();
            if (file != null) {
                Module module = ModuleUtil.findModuleForFile(file, project);
                if (module != null) {
                    LOG.info("Detected module from PSI element: " + module.getName());
                    return module.getName();
                }
            }
        }
        
        LOG.info("No module detected from context");
        return null;
    }
}

