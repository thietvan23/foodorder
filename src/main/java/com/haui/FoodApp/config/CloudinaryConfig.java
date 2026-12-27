package com.haui.FoodApp.config;

import com.cloudinary.Cloudinary;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "cloudinary")
public class CloudinaryConfig {
    private String cloudName;
    private String apiKey;
    private String apiSecret;

    @Bean
    Cloudinary cloudinary() {
        Map<String, String> settings = new HashMap<>();
        if (hasText(cloudName)) settings.put("cloud_name", cloudName);
        if (hasText(apiKey)) settings.put("api_key", apiKey);
        if (hasText(apiSecret)) settings.put("api_secret", apiSecret);
        return new Cloudinary(settings);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
