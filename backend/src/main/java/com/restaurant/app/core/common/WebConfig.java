package com.restaurant.app.core.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.regex.Pattern;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private static final Pattern SAFE_IMAGE_FILENAME =
            Pattern.compile("^[a-zA-Z0-9_-]+\\.(webp|png|jpe?g)$", Pattern.CASE_INSENSITIVE);

    private final String localPath;

    public WebConfig(@Value("${app.storage.local-path:./uploads/dishes/}") String localPath) {
        this.localPath = localPath;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path dishesDir = Paths.get(localPath).toAbsolutePath().normalize();

        String location = dishesDir.toUri().toString();
        if (!location.endsWith("/")) {
            location += "/";
        }

        registry.addResourceHandler("/uploads/dishes/**")
                .addResourceLocations(location)
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .resourceChain(true)
                .addResolver(safeImageResolver());

        Path parentDir = dishesDir.getParent();
        Path customersDir = (parentDir != null ? parentDir.resolve("customers") : dishesDir.resolve("customers")).normalize();
        String customersLocation = customersDir.toUri().toString();
        if (!customersLocation.endsWith("/")) {
            customersLocation += "/";
        }
        registry.addResourceHandler("/uploads/customers/**")
                .addResourceLocations(customersLocation)
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .resourceChain(true)
                .addResolver(safeImageResolver());
    }

    private PathResourceResolver safeImageResolver() {
        return new PathResourceResolver() {
            @Override
            protected Resource getResource(String resourcePath, Resource location) throws IOException {
                if (resourcePath == null || !SAFE_IMAGE_FILENAME.matcher(resourcePath).matches()) {
                    return null;
                }
                return super.getResource(resourcePath, location);
            }
        };
    }
}
