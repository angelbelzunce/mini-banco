package com.minibanco.accounts.event;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class TransferEventPublisher {
    private static final String TOPIC = "transfers";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;

    public TransferEventPublisher(KafkaTemplate<String, String> kafkaTemplate, JsonMapper jsonMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
    }

    public void publish(TransferEvent event) {

        kafkaTemplate.send(TOPIC, jsonMapper.writeValueAsString(event)).join();

    }
}
