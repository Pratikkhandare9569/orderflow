package com.pratik.orderflow.common;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Only active with orderflow.kafka.enabled=true (the "docker" profile). */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "orderflow.kafka.enabled", havingValue = "true")
public class KafkaConfig {

    /** Created at startup if missing. 3 partitions = up to 3 consumers can work in parallel. */
    @Bean
    NewTopic orderEventsTopic(@Value("${orderflow.kafka.topic}") String topic) {
        return TopicBuilder.name(topic).partitions(3).replicas(1).build();
    }
}
