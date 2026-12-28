package com.evortak.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.support.RequestContextUtils;

@Configuration
public class HouseNavigation implements WebMvcConfigurer, HandlerInterceptor {
    private final HouseService houses;

    public HouseNavigation(HouseService houses) {
        this.houses = houses;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/tasks", "/expenses", "/shopping");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (!"GET".equals(request.getMethod()) || request.getUserPrincipal() == null) return true;
        if (houses.current(request.getUserPrincipal().getName()).getHouse() != null) return true;
        String target = request.getContextPath() + "/house";
        RequestContextUtils.getOutputFlashMap(request).put("warning",
                "Önce bir ev oluşturmalı veya davet koduyla bir eve katılmalısınız.");
        RequestContextUtils.saveOutputFlashMap(target, request, response);
        response.sendRedirect(target);
        return false;
    }
}
