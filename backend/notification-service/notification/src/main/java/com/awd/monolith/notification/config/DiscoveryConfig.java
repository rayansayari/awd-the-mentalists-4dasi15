package com.awd.monolith.notification.config;

import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.context.annotation.Configuration;

/**
 * Enables service discovery registration (Eureka client) for notification-service.
 */
@Configuration
@EnableDiscoveryClient
public class DiscoveryConfig {
}
