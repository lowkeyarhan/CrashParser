package com.inito.crashParser.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Set;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    // Only the local frontend dev/preview servers may call the API from a browser.
    private static final Set<String> ALLOWED_ORIGINS = Set.of(
            "http://localhost:5173",
            "http://127.0.0.1:5173",
            "http://localhost:4173",
            "http://127.0.0.1:4173");

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(ALLOWED_ORIGINS.toArray(String[]::new))
                .allowedMethods("GET", "POST")
                .allowedHeaders("*");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Blocks state-changing requests sent by other websites (for example a
        // hidden form posting to /api/reset). curl and scripts without an Origin
        // header still work.
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                String method = request.getMethod();
                if (method.equals("GET") || method.equals("HEAD") || method.equals("OPTIONS")) {
                    return true;
                }
                String origin = request.getHeader("Origin");
                if (origin != null && !ALLOWED_ORIGINS.contains(origin)) {
                    response.setStatus(HttpStatus.FORBIDDEN.value());
                    return false;
                }
                return true;
            }
        }).addPathPatterns("/api/**");
    }
}
