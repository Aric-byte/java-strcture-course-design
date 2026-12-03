package com.cms.config;

import jakarta.servlet.Filter;
import jakarta.servlet.MultipartConfigElement;
import jakarta.servlet.ServletRegistration;
import org.springframework.web.filter.CharacterEncodingFilter;
import org.springframework.web.servlet.support.AbstractAnnotationConfigDispatcherServletInitializer;

/** Web 容器初始化配置（零 web.xml） */
public class ServletContainersInitConfig extends AbstractAnnotationConfigDispatcherServletInitializer {

    @Override
    protected Class<?>[] getRootConfigClasses() {
        return new Class<?>[]{SpringConfig.class};
    }

    @Override
    protected Class<?>[] getServletConfigClasses() {
        return new Class<?>[]{SpringMvcConfig.class};
    }

    @Override
    protected String[] getServletMappings() {
        return new String[]{"/"};
    }

    @Override
    protected Filter[] getServletFilters() {
        CharacterEncodingFilter filter = new CharacterEncodingFilter();
        filter.setEncoding("UTF-8");
        // 仅强制请求编码为 UTF-8，避免触发 Tomcat DefaultServlet 在 Windows 下将 UTF-8 静态 HTML 按 GBK 二次转码
        filter.setForceRequestEncoding(true);
        filter.setForceResponseEncoding(false);
        return new Filter[]{filter};
    }

    @Override
    protected void customizeRegistration(ServletRegistration.Dynamic registration) {
        // 启用 Servlet 3+ 文件上传支持：单文件最大 20MB，总请求最大 50MB
        registration.setMultipartConfig(
                new MultipartConfigElement("", 20L * 1024 * 1024, 50L * 1024 * 1024, 1024 * 1024));
    }
}
