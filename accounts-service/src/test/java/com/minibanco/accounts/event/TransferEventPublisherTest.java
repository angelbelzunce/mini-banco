package com.minibanco.accounts.event;

import org.apache.kafka.common.KafkaException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class TransferEventPublisherTest {

    @Mock
    KafkaTemplate<String, String> kafkaTemplate;

    TransferEventPublisher transferEventPublisher;

    @BeforeEach
    void setUp(){
        transferEventPublisher = new TransferEventPublisher(kafkaTemplate, JsonMapper.builder().build());
    }

    @Test
    void publish_sendsEventAsJsonToTransfersTopic() {
        TransferEvent transferEvent = new TransferEvent(42L, "ana", "luis");
        String json = "{\"transferId\":42,\"senderUsername\":\"ana\",\"recipientUsername\":\"luis\"}";

        when(kafkaTemplate.send("transfers", json)).thenReturn(CompletableFuture.completedFuture(null));

        transferEventPublisher.publish(transferEvent);

        verify(kafkaTemplate).send("transfers", json);
    }

    @Test
    void publish_whenKafkaIsDown_throwsSoTheRelayRetries() {
        TransferEvent transferEvent = new TransferEvent(42L, "ana", "luis");

        when(kafkaTemplate.send(anyString(), anyString())).thenThrow(new KafkaException("Kafka is down"));

        assertThrows(KafkaException.class, () -> transferEventPublisher.publish(transferEvent));
    }
}
