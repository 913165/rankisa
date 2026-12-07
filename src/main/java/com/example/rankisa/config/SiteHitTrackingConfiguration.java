package com.example.rankisa.config;

import com.example.rankisa.service.SiteHitService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SiteHitTrackingConfiguration implements WebMvcConfigurer {
    private final SitePageHitInterceptor sitePageHitInterceptor;

    public SiteHitTrackingConfiguration(SitePageHitInterceptor sitePageHitInterceptor) {
        this.sitePageHitInterceptor = sitePageHitInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(sitePageHitInterceptor);
    }

    @Component
    static class SitePageHitInterceptor implements HandlerInterceptor {
        private final SiteHitService siteHitService;

        SitePageHitInterceptor(SiteHitService siteHitService) {
            this.siteHitService = siteHitService;
        }

        @Override
        public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                   Exception exception) {
            if (!(handler instanceof HandlerMethod)
                    || !"GET".equals(request.getMethod())
                    || exception != null
                    || response.getStatus() < 200 || response.getStatus() >= 300) {
                return;
            }
            String path = request.getRequestURI().substring(request.getContextPath().length());
            if (path.equals("/admin") || path.startsWith("/admin/") || path.equals("/error")) {
                return;
            }
            siteHitService.recordHit();
        }
    }
}
