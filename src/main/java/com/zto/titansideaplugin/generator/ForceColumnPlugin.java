package com.zto.titansideaplugin.generator;

import org.mybatis.generator.api.IntrospectedColumn;
import org.mybatis.generator.api.IntrospectedTable;
import org.mybatis.generator.api.PluginAdapter;
import org.mybatis.generator.api.dom.java.Field;
import org.mybatis.generator.api.dom.java.TopLevelClass;
import org.mybatis.generator.api.dom.java.FullyQualifiedJavaType;

import java.util.List;
import java.util.Properties;

/**
 * 强制生成 @Column 注解的插件
 * 
 * MyBatis Generator 在某些情况下会省略 @Column 注解，特别是当属性名与列名相同时。
 * 这个插件确保每个字段都有 @Column 注解，无论属性名和列名是否相同。
 */
public class ForceColumnPlugin extends PluginAdapter {

    @Override
    public boolean modelBaseRecordClassGenerated(TopLevelClass topLevelClass,
                                                 IntrospectedTable introspectedTable) {
        // 为所有字段添加 @Column 注解
        addColumnAnnotations(topLevelClass, introspectedTable.getAllColumns());
        return true;
    }
    
    @Override
    public boolean modelPrimaryKeyClassGenerated(TopLevelClass topLevelClass,
                                                 IntrospectedTable introspectedTable) {
        // 为主键字段添加 @Column 注解
        addColumnAnnotations(topLevelClass, introspectedTable.getPrimaryKeyColumns());
        return true;
    }
    
    @Override
    public boolean modelRecordWithBLOBsClassGenerated(TopLevelClass topLevelClass,
                                                      IntrospectedTable introspectedTable) {
        // 为BLOB字段添加 @Column 注解
        addColumnAnnotations(topLevelClass, introspectedTable.getBLOBColumns());
        return true;
    }
    
    /**
     * 为指定的列添加 @Column 注解
     */
    private void addColumnAnnotations(TopLevelClass topLevelClass, List<IntrospectedColumn> columns) {
        for (IntrospectedColumn column : columns) {
            // 查找对应的字段
            Field field = findField(topLevelClass, column.getJavaProperty());
            if (field != null) {
                // 检查是否已经有 @Column 注解
                boolean hasColumnAnnotation = field.getAnnotations().stream()
                    .anyMatch(annotation -> annotation.contains("@Column"));
                
                // 如果没有 @Column 注解，则添加
                if (!hasColumnAnnotation) {
                    StringBuilder sb = new StringBuilder();
                    sb.append("@Column(name = \"");
                    sb.append(column.getActualColumnName());
                    sb.append("\"");
                    
//                    // 如果字段可为空，添加 nullable 属性
//                    if (column.isNullable()) {
//                        sb.append(", nullable = true");
//                    } else {
//                        sb.append(", nullable = false");
//                    }
//
//                    // 如果有默认值，添加
//                    if (column.getDefaultValue() != null) {
//                        sb.append(", columnDefinition = \"");
//                        sb.append(column.getDefaultValue());
//                        sb.append("\"");
//                    }
                    
                    sb.append(")");
                    
                    field.addAnnotation(sb.toString());
                }
            }
        }
    }
    
    /**
     * 查找字段
     */
    private Field findField(TopLevelClass topLevelClass, String propertyName) {
        for (Field field : topLevelClass.getFields()) {
            if (field.getName().equals(propertyName)) {
                return field;
            }
        }
        return null;
    }

    @Override
    public boolean validate(List<String> warnings) {
        return true;
    }
}