package com.monedasegura.decision.model;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RetrainingProperties.class)
public class RetrainingConfiguration {

}
