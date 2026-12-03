package com.cms.aspect;

import com.cms.annotation.HistorySnapshot;
import com.cms.service.ArticleHistoryService;
import org.apache.log4j.Logger;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 文章历史快照切面（根容器）。
 *
 * <p>为什么放在根容器：它拦截的是 {@code ArticleServiceImpl}（Service 层），
 * 而 SpringMVC 子容器里的切面只能代理 Controller。这里通过
 * {@code SpringConfig#historySnapshotAspect(...)} 注册为根容器 Bean，
 * 并在 {@code SpringConfig} 上开启 {@code @EnableAspectJAutoProxy(proxyTargetClass = true)}。</p>
 *
 * <p>事务边界：用 {@link TransactionTemplate} 把「写快照 + 执行业务更新」包在同一个事务里，
 * 业务抛异常时快照一并回滚，避免留下脏历史。</p>
 */
@Aspect
public class HistorySnapshotAspect {

    private static final Logger log = Logger.getLogger(HistorySnapshotAspect.class);

    private final ArticleHistoryService historyService;
    private final TransactionTemplate transactionTemplate;

    public HistorySnapshotAspect(ArticleHistoryService historyService,
                                 PlatformTransactionManager transactionManager) {
        this.historyService = historyService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Around("@annotation(historySnapshot)")
    public Object around(ProceedingJoinPoint pjp, HistorySnapshot historySnapshot) throws Throwable {
        Long articleId = extractArticleId(pjp.getArgs());
        if (articleId == null) {
            log.warn("HistorySnapshot 未解析到文章ID，跳过快照：" + pjp.getSignature().toShortString());
            return pjp.proceed();
        }
        String reason = historySnapshot.reason();
        return transactionTemplate.execute(status -> {
            try {
                historyService.snapshot(articleId, reason);
                return pjp.proceed();
            } catch (RuntimeException e) {
                status.setRollbackOnly();
                throw e;
            } catch (Throwable e) {
                status.setRollbackOnly();
                throw new IllegalStateException("历史快照/业务更新失败", e);
            }
        });
    }

    /** 约定第一个参数是文章ID；不满足时在参数里找第一个 Long，避免硬编码方法名 */
    private Long extractArticleId(Object[] args) {
        if (args == null || args.length == 0) {
            return null;
        }
        if (args[0] instanceof Long) {
            return (Long) args[0];
        }
        for (Object arg : args) {
            if (arg instanceof Long) {
                return (Long) arg;
            }
        }
        return null;
    }
}
