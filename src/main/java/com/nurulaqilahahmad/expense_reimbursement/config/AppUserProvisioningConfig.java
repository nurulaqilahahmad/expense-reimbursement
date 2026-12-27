package com.nurulaqilahahmad.expense_reimbursement.config;

import com.nurulaqilahahmad.expense_reimbursement.service.AppUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Makes sure every authenticated Keycloak user has an app user before a controller runs. */
@Configuration
public class AppUserProvisioningConfig implements WebMvcConfigurer {

    private final AppUserService appUserService;

    public AppUserProvisioningConfig(AppUserService appUserService) {
        this.appUserService = appUserService;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                if (request.getUserPrincipal() instanceof JwtAuthenticationToken authentication) {
                    appUserService.createIfMissing(authentication.getToken(), authentication.getAuthorities());
                }
                return true;
            }
        }).addPathPatterns("/api/**");
    }
}
