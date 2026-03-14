package com.ecommerce.notificationservice.config;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.support.serializer.JsonDeserializer;

import java.util.HashMap;
import java.util.Map;

@EnableKafka
@Configuration
public class KafkaConsumerConfig {

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapServers;

    @Value("${spring.kafka.consumer.group-id:notification-service-group}")
    private String groupId;

    @Bean
    public ConsumerFactory<String, Object> consumerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,  bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG,            groupId);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,   StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,  JsonDeserializer.class);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,  "earliest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,  false);
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG,    10);
        /*
         * CHANGED: Spring Kafka 3.x — JsonDeserializer property names changed.
         * OLD: JsonDeserializer.TRUSTED_PACKAGES  (string "spring.json.trusted.packages")
         * NEW: same constant, but recommended to also set VALUE_DEFAULT_TYPE explicitly
         *      and use ADD_TYPE_INFO_HEADERS=false on producer side (already done).
         */
        props.put(JsonDeserializer.TRUSTED_PACKAGES,  "com.ecommerce.*,java.util");
        props.put(JsonDeserializer.VALUE_DEFAULT_TYPE, "java.util.LinkedHashMap");
        props.put(JsonDeserializer.USE_TYPE_INFO_HEADERS, false);
        return new DefaultKafkaConsumerFactory<>(props);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, Object> kafkaListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, Object> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory());

        /*
         * CHANGED: ContainerProperties.AckMode API unchanged, but
         * Spring Kafka 3.x enforces that manual ACK must use MANUAL or MANUAL_IMMEDIATE.
         * MANUAL_IMMEDIATE commits the offset immediately on acknowledgment call.
         */
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        factory.setConcurrency(3);
        factory.getContainerProperties().setPollTimeout(3000);

        /*
         * ADDED: Observation support (Micrometer tracing via Spring Boot 3.x auto-config).
         * Enables distributed tracing headers on Kafka consumer spans automatically.
         */
        factory.getContainerProperties().setObservationEnabled(true);

        return factory;
    }
}
