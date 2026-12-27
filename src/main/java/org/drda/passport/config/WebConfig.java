package org.drda.passport.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebConfig implements WebMvcConfigurer {

    private final AccountCheck accountCheck;

    WebConfig(AccountCheck accountCheck) {
        this.accountCheck = accountCheck;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(accountCheck)
                .excludePathPatterns("/css/**", "/js/**", "/fonts/**", "/vendor/**", "/error");
    }
}
