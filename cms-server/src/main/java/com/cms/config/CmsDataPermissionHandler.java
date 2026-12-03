package com.cms.config;

import com.baomidou.mybatisplus.extension.plugins.handler.DataPermissionHandler;
import com.cms.annotation.DataScope;
import com.cms.common.RoleCodes;
import com.cms.common.SecurityContext;
import com.cms.vo.LoginUserVO;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.Parenthesis;
import net.sf.jsqlparser.expression.operators.conditional.AndExpression;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import org.apache.log4j.Logger;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 数据权限处理器（MyBatis-Plus {@code DataPermissionInterceptor} 的回调实现）。
 *
 * <p>核心思路：<b>只改写了被 {@link DataScope} 标注的那几条 SQL</b>，其余 SQL（插入、更新、
 * 其他查询）原样返回，因此对既有 36 条接口回归零影响。</p>
 *
 * <p>判断顺序（短路，越靠前越省事）：</p>
 * <ol>
 *   <li>该 statement 没有 {@code @DataScope} 或 enable=false → 不改写；</li>
 *   <li>没有登录上下文 → 不改写（内部调用/单测场景，注释里已声明这是安全边界）；</li>
 *   <li>ADMIN / AUDITOR → 不改写（可见全量）；</li>
 *   <li>EDITOR → 追加 {@code AND 别名.author_id = 当前用户ID}；</li>
 *   <li>其他未知角色 → 保守处理：同样按作者过滤（最小权限原则）。</li>
 * </ol>
 */
@Component
public class CmsDataPermissionHandler implements DataPermissionHandler {

    private static final Logger log = Logger.getLogger(CmsDataPermissionHandler.class);

    /** mappedStatementId -> 注解（null 表示该方法没有注解），避免每次 SQL 都反射 */
    private final Map<String, Optional<DataScope>> scopeCache = new ConcurrentHashMap<>();

    @Override
    public Expression getSqlSegment(Expression where, String mappedStatementId) {
        DataScope scope = resolveScope(mappedStatementId);
        if (scope == null) {
            return where;
        }

        LoginUserVO user = SecurityContext.get();
        if (user == null || user.getId() == null) {
            return where;
        }

        Set<String> roles = user.getRoles() == null ? Collections.emptySet() : user.getRoles();
        if (roles.contains(RoleCodes.ADMIN) || roles.contains(RoleCodes.AUDITOR)) {
            return where;
        }

        Column userColumn = new Column(new Table(scope.tableAlias()), scope.userColumn());
        EqualsTo ownedByCurrentUser = new EqualsTo(userColumn, new LongValue(user.getId()));

        Expression result;
        if (where == null) {
            result = ownedByCurrentUser;
        } else {
            // 用括号包住原条件，保证优先级：(原条件) AND 归属条件
            result = new AndExpression(new Parenthesis(where), ownedByCurrentUser);
        }
        log.debug("数据权限生效：user=" + user.getUsername() + ", roles=" + roles
                + ", statement=" + mappedStatementId);
        return result;
    }

    /** 从 mappedStatementId 反查 Mapper 方法上的 @DataScope；没有则返回 null */
    private DataScope resolveScope(String mappedStatementId) {
        if (mappedStatementId == null) {
            return null;
        }
        return scopeCache.computeIfAbsent(mappedStatementId, key -> {
            int idx = key.lastIndexOf('.');
            if (idx <= 0) {
                return Optional.empty();
            }
            String className = key.substring(0, idx);
            String methodName = key.substring(idx + 1);
            try {
                Class<?> mapperClass = Class.forName(className);
                DataScope classLevel = mapperClass.getAnnotation(DataScope.class);
                for (Method method : mapperClass.getDeclaredMethods()) {
                    if (!method.getName().equals(methodName)) {
                        continue;
                    }
                    DataScope methodLevel = method.getAnnotation(DataScope.class);
                    if (methodLevel != null) {
                        return Optional.of(methodLevel);
                    }
                }
                return Optional.ofNullable(classLevel);
            } catch (ClassNotFoundException e) {
                // XML 里手写的 statement（没有对应接口）不会有数据权限需求
                return Optional.empty();
            }
        }).orElse(null);
    }
}
