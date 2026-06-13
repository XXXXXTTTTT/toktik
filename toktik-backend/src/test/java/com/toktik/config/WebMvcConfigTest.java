package com.toktik.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebMvcConfigTest {

    @Test
    void addResourceHandlersRegistersUploadsAndSwaggerUiAssets() {
        StaticWebApplicationContext context = new StaticWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.refresh();
        ResourceHandlerRegistry registry = new ResourceHandlerRegistry(context, context.getServletContext());

        new WebMvcConfig().addResourceHandlers(registry);

        assertTrue(registry.hasMappingForPattern("/uploads/**"));
        assertTrue(registry.hasMappingForPattern("/swagger-ui/**"));
        assertLocation(registry, "/uploads/**", "file:" + System.getProperty("user.dir") + "/uploads/");
        assertLocation(registry, "/swagger-ui/**", "classpath:/META-INF/resources/webjars/springfox-swagger-ui/");
    }

    @SuppressWarnings("unchecked")
    private void assertLocation(ResourceHandlerRegistry registry, String pathPattern, String expectedLocation) {
        List<Object> registrations = (List<Object>) ReflectionTestUtils.getField(registry, "registrations");
        Object registration = registrations.stream()
                .filter(item -> Arrays.asList((String[]) ReflectionTestUtils.getField(item, "pathPatterns"))
                        .contains(pathPattern))
                .findFirst()
                .orElseThrow();
        List<String> locationValues = (List<String>) ReflectionTestUtils.getField(registration, "locationValues");
        assertEquals(List.of(expectedLocation), locationValues);
    }
}
