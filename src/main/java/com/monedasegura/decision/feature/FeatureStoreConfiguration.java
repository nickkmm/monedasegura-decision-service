package com.monedasegura.decision.feature;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(FeatureStoreProperties.class)
public class FeatureStoreConfiguration {

}
