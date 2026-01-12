package com.zto.titansideaplugin.generator;

import org.mybatis.generator.api.IntrospectedTable;
import org.mybatis.generator.api.PluginAdapter;
import org.mybatis.generator.api.dom.java.Interface;
import org.mybatis.generator.api.dom.java.Method;
import org.mybatis.generator.api.dom.xml.XmlElement;

import java.util.List;

/**
 * 自定义插件：阻止在 XML 和 Mapper.java 中生成 Example 相关的方法
 * 并且可以选择性地移除基本 CRUD 方法
 * 
 * 目的：允许生成 Example.java 类，但不在 XML 文件和 Mapper 接口中生成对应的方法
 * 原因：Mapper 接口继承了 tk.mybatis.mapper.common.Mapper，已经提供了这些方法
 * 
 * 这个插件会拦截以下方法的生成：
 * - selectByExample
 * - selectByExampleWithBLOBs
 * - deleteByExample
 * - countByExample
 * - updateByExampleSelective
 * - updateByExample
 * - updateByExampleWithBLOBs
 * - 基本 CRUD 方法（可通过属性配置）
 */
public class RemoveExampleXmlMethodsPlugin extends PluginAdapter {
    
    private boolean removeBasicMethods = false; // 是否移除基本 CRUD 方法
    private boolean removeExampleMethods = false; // 是否移除 Example 方法

    @Override
    public boolean validate(List<String> warnings) {
        // 读取配置属性
        String removeBasic = properties.getProperty("removeBasicMethods");
        if ("true".equalsIgnoreCase(removeBasic)) {
            removeBasicMethods = true;
        }
        
        String removeExample = properties.getProperty("removeExampleMethods");
        if ("true".equalsIgnoreCase(removeExample)) {
            removeExampleMethods = true;
        }
        return true;
    }

    /**
     * 阻止生成 selectByExample (without BLOBs)
     */
    @Override
    public boolean sqlMapSelectByExampleWithoutBLOBsElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return !removeExampleMethods; // 如果需要移除则返回 false
    }

    /**
     * 阻止生成 selectByExample (with BLOBs)
     */
    @Override
    public boolean sqlMapSelectByExampleWithBLOBsElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }

    /**
     * 阻止生成 deleteByExample
     */
    @Override
    public boolean sqlMapDeleteByExampleElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }

    /**
     * 阻止生成 countByExample
     */
    @Override
    public boolean sqlMapCountByExampleElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }

    /**
     * 阻止生成 updateByExampleSelective
     */
    @Override
    public boolean sqlMapUpdateByExampleSelectiveElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }

    /**
     * 阻止生成 updateByExampleWithBLOBs
     */
    @Override
    public boolean sqlMapUpdateByExampleWithBLOBsElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }

    /**
     * 阻止生成 updateByExample (without BLOBs)
     */
    @Override
    public boolean sqlMapUpdateByExampleWithoutBLOBsElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }

    /**
     * 阻止生成 Example_Where_Clause（Example 使用的 WHERE 子句片段）
     */
    @Override
    public boolean sqlMapExampleWhereClauseElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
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
    
    // ========== 以下是拦截 Mapper.java 接口中的 Example 方法 ==========
    
    /**
     * 阻止在 Mapper 接口中生成 countByExample 方法
     */
    @Override
    public boolean clientCountByExampleMethodGenerated(
            Method method, Interface interfaze, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }
    
    /**
     * 阻止在 Mapper 接口中生成 deleteByExample 方法
     */
    @Override
    public boolean clientDeleteByExampleMethodGenerated(
            Method method, Interface interfaze, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }
    
    /**
     * 阻止在 Mapper 接口中生成 selectByExampleWithBLOBs 方法
     */
    @Override
    public boolean clientSelectByExampleWithBLOBsMethodGenerated(
            Method method, Interface interfaze, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }
    
    /**
     * 阻止在 Mapper 接口中生成 selectByExampleWithoutBLOBs 方法
     */
    @Override
    public boolean clientSelectByExampleWithoutBLOBsMethodGenerated(
            Method method, Interface interfaze, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }
    
    /**
     * 阻止在 Mapper 接口中生成 updateByExampleSelective 方法
     */
    @Override
    public boolean clientUpdateByExampleSelectiveMethodGenerated(
            Method method, Interface interfaze, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }
    
    /**
     * 阻止在 Mapper 接口中生成 updateByExampleWithBLOBs 方法
     */
    @Override
    public boolean clientUpdateByExampleWithBLOBsMethodGenerated(
            Method method, Interface interfaze, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }
    
    /**
     * 阻止在 Mapper 接口中生成 updateByExampleWithoutBLOBs 方法
     */
    @Override
    public boolean clientUpdateByExampleWithoutBLOBsMethodGenerated(
            Method method, Interface interfaze, IntrospectedTable introspectedTable) {
        return !removeExampleMethods;
    }
    
    // ========== 以下是拦截 Mapper.java 接口中的基本 CRUD 方法 ==========
    
    /**
     * 阻止在 Mapper 接口中生成 insert 方法
     */
    @Override
    public boolean clientInsertMethodGenerated(
            Method method, Interface interfaze, IntrospectedTable introspectedTable) {
        return !removeBasicMethods; // 如果需要移除则返回 false
    }
    
    /**
     * 阻止在 Mapper 接口中生成 selectByPrimaryKey 方法
     */
    @Override
    public boolean clientSelectByPrimaryKeyMethodGenerated(
            Method method, Interface interfaze, IntrospectedTable introspectedTable) {
        return !removeBasicMethods;
    }
    
    /**
     * 阻止在 Mapper 接口中生成 updateByPrimaryKey 方法
     */
    @Override
    public boolean clientUpdateByPrimaryKeyWithoutBLOBsMethodGenerated(
            Method method, Interface interfaze, IntrospectedTable introspectedTable) {
        return !removeBasicMethods;
    }
    
    /**
     * 阻止在 Mapper 接口中生成 deleteByPrimaryKey 方法
     */
    @Override
    public boolean clientDeleteByPrimaryKeyMethodGenerated(
            Method method, Interface interfaze, IntrospectedTable introspectedTable) {
        return !removeBasicMethods;
    }
    
    // ========== 以下是拦截 XML 中的基本 CRUD 方法 ==========
    
    /**
     * 阻止在 XML 中生成 insert 方法
     */
    @Override
    public boolean sqlMapInsertElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return !removeBasicMethods;
    }
    
    /**
     * 阻止在 XML 中生成 selectByPrimaryKey 方法
     */
    @Override
    public boolean sqlMapSelectByPrimaryKeyElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return !removeBasicMethods;
    }
    
    /**
     * 阻止在 XML 中生成 updateByPrimaryKey 方法
     */
    @Override
    public boolean sqlMapUpdateByPrimaryKeyWithoutBLOBsElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return !removeBasicMethods;
    }
    
    /**
     * 阻止在 XML 中生成 deleteByPrimaryKey 方法
     */
    @Override
    public boolean sqlMapDeleteByPrimaryKeyElementGenerated(
            XmlElement element, IntrospectedTable introspectedTable) {
        return !removeBasicMethods;
    }
}
