package com.seby.jobleaf.infrastructure.config;

import com.seby.jobleaf.infrastructure.web.controller.FaviconController;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.config.annotation.ApiVersionConfigurer;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    /**
     * {@inheritDoc}
     */
    @Override
    public void configureApiVersioning(ApiVersionConfigurer configurer) {
        configurer.useMediaTypeParameter(MediaType.parseMediaType("application/vnd.jobleaf+json"), "v")
                .addSupportedVersions("1.0", "2.0").setDefaultVersion("1.0");
    }

    /**
     * {@inheritDoc}
     * <p>
     * Every API controller lives under {@code /jobleaf}. The favicon is the exception: browsers always ask for it at
     * the root, {@code /favicon.ico}.
     */
    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix("/jobleaf", controller -> controller != FaviconController.class);
    }
}
