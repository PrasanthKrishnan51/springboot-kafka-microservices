package com.ecommerce.apigateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// CHANGED: @EnableEurekaClient removed — auto-detected via spring-cloud-starter-netflix-eureka-client
// on the classpath in Spring Cloud 2023.0.x
@SpringBootApplication
public class ApiGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
