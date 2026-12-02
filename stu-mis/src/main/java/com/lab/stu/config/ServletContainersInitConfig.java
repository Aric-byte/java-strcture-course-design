package com.lab.stu.config;

import org.springframework.web.filter.CharacterEncodingFilter;
import org.springframework.web.servlet.support.AbstractAnnotationConfigDispatcherServletInitializer;

import jakarta.servlet.Filter;

/**
 * Web 容器初始化：注册前端控制器与编码过滤器（替代 web.xml）。
 *
 * <p>Servlet 3.0 规范下，容器启动时会通过 SPI 发现
 * {@link org.springframework.web.SpringServletContainerInitializer}，
 * 进而回调本类的三个 get 方法，完成 DispatcherServlet 的注册。</p>
 *
 * @author 杨皓童
 */
public class ServletContainersInitConfig
        extends AbstractAnnotationConfigDispatcherServletInitializer {

    /** Spring 根容器：Service / Mapper / 事务 / 数据源 */
    @Override
    protected Class<?>[] getRootConfigClasses() {
        return new Class<?>[]{SpringConfig.class};
    }

    /** SpringMVC 子容器：Controller / 拦截器 / 消息转换器 */
    @Override
    protected Class<?>[] getServletConfigClasses() {
        return new Class<?>[]{SpringMvcConfig.class};
    }

    /** DispatcherServlet 映射路径："/" 接管除 JSP 外的全部请求 */
    @Override
    protected String[] getServletMappings() {
        return new String[]{"/"};
    }

    /**
     * 注册字符编码过滤器。
     * forceEncoding=true 保证响应侧也设置 UTF-8，避免 JSON 中文乱码。
     */
    @Override
    protected Filter[] getServletFilters() {
        CharacterEncodingFilter filter = new CharacterEncodingFilter();
        filter.setEncoding("UTF-8");
        filter.setForceEncoding(true);
        return new Filter[]{filter};
    }
}
