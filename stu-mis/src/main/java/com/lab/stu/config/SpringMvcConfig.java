package com.lab.stu.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.lab.stu.interceptor.LoginInterceptor;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.DefaultServletHandlerConfigurer;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * SpringMVC 子容器配置：注解驱动、跨域、拦截器、静态资源放行、JSON 序列化、AOP 切面。
 *
 * <p>注意：日志切面 {@code WebLogAspect} 必须随 Controller 一起注册在子容器中。
 * 父容器的 AOP 基础设施只代理父容器内的 Bean，无法作用于子容器的 Controller，
 * 这正是"切面写了却没有日志"的典型原因。</p>
 */
@Configuration
@EnableWebMvc
@EnableAspectJAutoProxy(proxyTargetClass = true)
@ComponentScan({"com.lab.stu.controller", "com.lab.stu.aspect", "com.lab.stu.common"})
public class SpringMvcConfig implements WebMvcConfigurer {

    /**
     * 静态资源放行：DispatcherServlet 映射 "/" 后，
     * 未命中 Controller 的请求交给容器默认 Servlet 处理。
     */
    @Override
    public void configureDefaultServletHandling(DefaultServletHandlerConfigurer cfg) {
        cfg.enable();
    }

    /** 全局跨域：适配前后端分离/ApiFox 调试 */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    /** 注册登录拦截器：登录接口与错误页放行 */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LoginInterceptor())
                .addPathPatterns("/**")
                .excludePathPatterns("/login", "/error", "/favicon.ico");
    }

    /**
     * JSON 消息转换器：注册 JavaTimeModule 让 LocalDate 输出 "yyyy-MM-dd"，
     * 而不是默认的时间戳数组 [2024,7,1]，并关闭时间戳格式。
     */
    @Override
    public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        ObjectMapper om = new ObjectMapper();
        om.registerModule(new JavaTimeModule());
        om.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        om.disable(SerializationFeature.FAIL_ON_EMPTY_BEANS);
        MappingJackson2HttpMessageConverter jackson =
                new MappingJackson2HttpMessageConverter(om);
        converters.add(0, jackson);
    }
}
