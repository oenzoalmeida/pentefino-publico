package com.pentefino.web;

import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

/** Resolve real resources first; only browser routes fall back to the SPA. */
@Configuration
public class SpaForwardController implements WebMvcConfigurer {
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String path, Resource location) throws IOException {
                        var resource = super.getResource(path, location);
                        if (resource != null) return resource;
                        if (path.contains(".") || reserved(path, "api") || reserved(path, "actuator")
                                || reserved(path, "error") || reserved(path, "assets")) return null;
                        return super.getResource("index.html", location);
                    }
                });
    }

    private static boolean reserved(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}
