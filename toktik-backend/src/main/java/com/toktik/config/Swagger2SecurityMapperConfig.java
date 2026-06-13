package com.toktik.config;

import io.swagger.models.auth.ApiKeyAuthDefinition;
import io.swagger.models.auth.In;
import io.swagger.models.auth.SecuritySchemeDefinition;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import springfox.documentation.service.ResourceListing;
import springfox.documentation.service.SecurityScheme;
import springfox.documentation.swagger2.mappers.SecurityMapper;

import java.util.Map;
import java.util.TreeMap;

/**
 * 修复 Springfox 3 在 Swagger 2 蓝图中映射 HTTP Bearer 时返回空安全定义的问题
 */
@Primary
@Component
public class Swagger2SecurityMapperConfig extends SecurityMapper {

    @Override
    public Map<String, SecuritySchemeDefinition> toSecuritySchemeDefinitions(ResourceListing from) {
        Map<String, SecuritySchemeDefinition> result = new TreeMap<>();
        if (from == null || from.getSecuritySchemes() == null) {
            // Swagger 元数据缺失时返回空定义，保证文档页面不因为安全配置渲染失败。
            return result;
        }
        for (SecurityScheme scheme : from.getSecuritySchemes()) {
            if ("http".equals(scheme.getType())) {
                // Springfox 对 HTTP Bearer 兼容不稳，这里显式转成 Authorization Header，方便现场调接口。
                ApiKeyAuthDefinition definition = new ApiKeyAuthDefinition("Authorization", In.HEADER);
                definition.setDescription(scheme.getDescription());
                result.put(scheme.getName(), definition);
            }
        }
        return result;
    }
}
