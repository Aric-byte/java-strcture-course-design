package com.lab.stu.config;

import com.alibaba.druid.pool.DruidDataSource;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.logging.log4j.Log4jImpl;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.bind.annotation.ControllerAdvice;

import javax.sql.DataSource;
import java.io.IOException;

/**
 * Spring 根容器配置：数据源、MyBatis-Plus 会话工厂、Mapper 扫描、声明式事务。
 *
 * <p>根容器不扫描 Controller、ControllerAdvice、Aspect 与其他 Configuration
 * （MVC 与全局异常处理由 SpringMVC 子容器负责），避免父子容器重复注册。</p>
 */
@Configuration
@ComponentScan(basePackages = "com.lab.stu",
        excludeFilters = {
                @ComponentScan.Filter(type = FilterType.ANNOTATION,
                        classes = {Controller.class, ControllerAdvice.class}),
                @ComponentScan.Filter(type = FilterType.ANNOTATION,
                        classes = org.aspectj.lang.annotation.Aspect.class),
                @ComponentScan.Filter(type = FilterType.ANNOTATION,
                        classes = Configuration.class)
        })
@PropertySource("classpath:jdbc.properties")
@PropertySource(value = "classpath:jdbc-local.properties", ignoreResourceNotFound = true)
@MapperScan("com.lab.stu.mapper")
@EnableTransactionManagement
public class SpringConfig {

    /** Druid 连接池：连接参数优先从 jdbc-local.properties 覆盖，代码中不出现明文口令 */
    @Bean(initMethod = "init", destroyMethod = "close")
    public DruidDataSource dataSource(@Value("${jdbc.driver}") String driver,
                                      @Value("${jdbc.url}") String url,
                                      @Value("${jdbc.username}") String user,
                                      @Value("${jdbc.password}") String pwd) {
        DruidDataSource ds = new DruidDataSource();
        ds.setDriverClassName(driver);
        ds.setUrl(url);
        ds.setUsername(user);
        ds.setPassword(pwd);
        ds.setInitialSize(5);
        ds.setMinIdle(5);
        ds.setMaxActive(20);
        ds.setMaxWait(60000);
        ds.setValidationQuery("SELECT 1");
        ds.setTestWhileIdle(true);
        return ds;
    }

    /** MyBatis-Plus 拦截器链：显式指定 MySQL 方言 */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor mp = new MybatisPlusInterceptor();
        mp.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return mp;
    }

    /** MyBatis-Plus 会话工厂：支持后续挂载 GlobalConfig（自动填充、逻辑删除等） */
    @Bean
    public MybatisSqlSessionFactoryBean sqlSessionFactory(DataSource ds,
                                                          MybatisPlusInterceptor mp) throws IOException {
        MybatisSqlSessionFactoryBean fb = new MybatisSqlSessionFactoryBean();
        fb.setDataSource(ds);
        fb.setTypeAliasesPackage("com.lab.stu.entity");
        fb.setMapperLocations(
                new PathMatchingResourcePatternResolver().getResources("classpath*:mapper/*.xml"));
        fb.setPlugins(mp);

        MybatisConfiguration cfg = new MybatisConfiguration();
        cfg.setMapUnderscoreToCamelCase(true);   // student_name -> studentName
        cfg.setLogImpl(Log4jImpl.class);         // SQL 日志交给 Log4j 输出
        fb.setConfiguration(cfg);
        return fb;
    }

    /** 声明式事务：MyBatis 场景使用 DataSourceTransactionManager */
    @Bean
    public DataSourceTransactionManager transactionManager(DataSource ds) {
        return new DataSourceTransactionManager(ds);
    }
}
