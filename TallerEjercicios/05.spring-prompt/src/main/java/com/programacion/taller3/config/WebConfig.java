package com.programacion.taller3.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

  @Override
  public void addCorsMappings(
      org.springframework.web.servlet.config.annotation.CorsRegistry registry) {
    registry
        .addMapping("/agent/**")
        .allowedOrigins("*")
        .allowedMethods("POST", "OPTIONS", "GET", "PUT", "DELETE")
        .allowedHeaders("*");
  }
}
