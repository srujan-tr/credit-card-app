package com.zbank.creditcard.config;

import com.zbank.common.kafka.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
@Profile("!test")
public class KafkaTopicConfig {

    @Bean
    NewTopic creditCheckRequestsTopic() {
        return TopicBuilder.name(KafkaTopics.CREDIT_CHECK_REQUESTS).partitions(1).replicas(1).build();
    }

    @Bean
    NewTopic creditScoreResultsTopic() {
        return TopicBuilder.name(KafkaTopics.CREDIT_SCORE_RESULTS).partitions(1).replicas(1).build();
    }

    @Bean
    NewTopic notificationEventsTopic() {
        return TopicBuilder.name(KafkaTopics.NOTIFICATION_EVENTS).partitions(1).replicas(1).build();
    }
}
