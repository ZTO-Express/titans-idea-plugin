package com.zto.titansideaplugin.action;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.module.ModuleUtil;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.zto.titansideaplugin.ui.GeneratorDialog;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * MyBatis Generator Action
 */
public class MyBatisGeneratorAction extends AnAction {
    
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        if (project == null) {
            return;
        }
        
        // 获取当前选中的模块
        String selectedModuleName = null;
        
        // 方法1: 从选中的文件获取模块
        VirtualFile selectedFile = e.getData(CommonDataKeys.VIRTUAL_FILE);
        if (selectedFile != null) {
            Module module = ModuleUtil.findModuleForFile(selectedFile, project);
            if (module != null) {
                selectedModuleName = module.getName();
            }
        }
        
        // 方法2: 从 PSI 元素获取模块（如果文件是 Java 文件）
        if (selectedModuleName == null) {
            com.intellij.psi.PsiElement psiElement = e.getData(CommonDataKeys.PSI_ELEMENT);
            if (psiElement != null) {
                VirtualFile file = psiElement.getContainingFile() != null ? 
                    psiElement.getContainingFile().getVirtualFile() : null;
                if (file != null) {
                    Module module = ModuleUtil.findModuleForFile(file, project);
                    if (module != null) {
                        selectedModuleName = module.getName();
                    }
                }
            }
        }
        
        // 打开生成器对话框，传入选中的模块名
        GeneratorDialog dialog = new GeneratorDialog(project, selectedModuleName);
        dialog.show();
    }
}

