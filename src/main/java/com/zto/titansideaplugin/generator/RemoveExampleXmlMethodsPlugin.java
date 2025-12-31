package com.zto.titansideaplugin.generator;

import org.mybatis.generator.api.IntrospectedTable;
import org.mybatis.generator.api.PluginAdapter;
import org.mybatis.generator.api.dom.xml.XmlElement;

import java.util.List;

/**
 * 自定义插件：阻止在 XML 中生成 Example 相关的方法
 * 
 * 目的：允许生成 Example.java 类，但不在 XML 文件中生成对应的 SQL 方法
 * 原因：Mapper 接口继承了 tk.mybatis.mapper.common.Mapper，已经提供了这些方法
 * 
 * 这个插件会拦截以下方法的 XML 生成：
 * - selectByExample
 * - selectByExampleWithBLOBs
 * - deleteByExample
 * - countByExample
 * - updateByExampleSelective
 * - updateByExample
 * - updateByExampleWithBLOBs
 */
public class RemoveExampleXmlMethodsPlugin extends PluginAdapter {

    @Override
    public boolean validate(List<String> warnings) {
        return true;
    }

    /**
     * 阻止生成 selectByExample (without BLOBs)
     */
    @Override
    public boolean sqlMapSelectByExampleWithoutBLOBsElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return false; // 返回 false 表示不生成
    }

    /**
     * 阻止生成 selectByExample (with BLOBs)
     */
    @Override
    public boolean sqlMapSelectByExampleWithBLOBsElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return false;
    }

    /**
     * 阻止生成 deleteByExample
     */
    @Override
    public boolean sqlMapDeleteByExampleElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return false;
    }

    /**
     * 阻止生成 countByExample
     */
    @Override
    public boolean sqlMapCountByExampleElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return false;
    }

    /**
     * 阻止生成 updateByExampleSelective
     */
    @Override
    public boolean sqlMapUpdateByExampleSelectiveElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return false;
    }

    /**
     * 阻止生成 updateByExampleWithBLOBs
     */
    @Override
    public boolean sqlMapUpdateByExampleWithBLOBsElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return false;
    }

    /**
     * 阻止生成 updateByExample (without BLOBs)
     */
    @Override
    public boolean sqlMapUpdateByExampleWithoutBLOBsElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return false;
    }

    /**
     * 阻止生成 Example_Where_Clause（Example 使用的 WHERE 子句片段）
     */
    @Override
    public boolean sqlMapExampleWhereClauseElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return false;
    }

    /**
     * 阻止生成 Base_Column_List（基础列列表，Example 方法会使用）
     * 注意：这个可能会影响其他方法，需要谨慎
     * 如果需要保留其他方法的 Base_Column_List，可以返回 true
     */
    @Override
    public boolean sqlMapBaseColumnListElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        // 保留 Base_Column_List，因为其他方法可能也需要
        return true;
    }
}
