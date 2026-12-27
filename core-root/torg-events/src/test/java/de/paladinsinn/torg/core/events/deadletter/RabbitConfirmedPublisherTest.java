/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.deadletter;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.ReturnListener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.amqp.AmqpIOException;
import org.springframework.amqp.rabbit.core.ChannelCallback;
import org.springframework.amqp.rabbit.core.RabbitOperations;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RabbitConfirmedPublisherTest {
    private static final byte[] BODY = {1, 2, 3};

    private final Channel channel = mock(Channel.class);
    private final RabbitOperations operations = mock(RabbitOperations.class);
    private final RabbitConfirmedPublisher publisher =
            new RabbitConfirmedPublisher(operations, Duration.ofMillis(1500));

    RabbitConfirmedPublisherTest() {
        when(operations.execute(any())).thenAnswer(invocation ->
                invocation.<ChannelCallback<?>>getArgument(0).doInRabbit(channel));
    }

    @AfterEach
    void clearInterrupt() {
        Thread.interrupted();
    }

    @Test
    void publishesMandatoryAndPersistentAndWaitsForTheConfirm() throws Exception {
        publisher.publish("ex", "key", "application/json", Map.<String, Object>of("h", "v"), BODY);

        InOrder order = inOrder(channel);
        order.verify(channel).confirmSelect();
        order.verify(channel).addReturnListener(any(ReturnListener.class));
        ArgumentCaptor<AMQP.BasicProperties> properties = ArgumentCaptor.forClass(AMQP.BasicProperties.class);
        order.verify(channel).basicPublish(eq("ex"), eq("key"), eq(true), properties.capture(), eq(BODY));
        order.verify(channel).waitForConfirmsOrDie(1500L);
        order.verify(channel).removeReturnListener(any(ReturnListener.class));
        assertThat(properties.getValue().getContentType()).isEqualTo("application/json");
        assertThat(properties.getValue().getDeliveryMode()).isEqualTo(2);
        assertThat(properties.getValue().getHeaders()).containsEntry("h", "v");
    }

    @Test
    void failsIfTheBrokerReturnsTheMessageAsUnroutable() throws Exception {
        ArgumentCaptor<ReturnListener> listener = ArgumentCaptor.forClass(ReturnListener.class);
        doAnswer(invocation -> {
            verify(channel).addReturnListener(listener.capture());
            listener.getValue().handleReturn(312, "NO_ROUTE", "ex", "key", null, BODY);
            return null;
        }).when(channel).waitForConfirmsOrDie(anyLong());

        assertThatThrownBy(() -> publisher.publish("ex", "key", null, Map.of(), BODY))
                .isInstanceOf(DeadLetterPublishException.class).hasMessageContaining("unroutable");
        verify(channel).removeReturnListener(listener.getValue());
    }

    @Test
    void failsIfTheBrokerNacksTheMessage() throws Exception {
        doThrow(new IOException("nack")).when(channel).waitForConfirmsOrDie(anyLong());

        assertThatThrownBy(() -> publisher.publish("ex", "key", null, Map.of(), BODY))
                .isInstanceOf(DeadLetterPublishException.class)
                .hasMessageContaining(IOException.class.getName()).hasMessageNotContaining("nack: ");
    }

    @Test
    void failsIfTheConfirmIsMissing() throws Exception {
        doThrow(new TimeoutException()).when(channel).waitForConfirmsOrDie(anyLong());

        assertThatThrownBy(() -> publisher.publish("ex", "key", null, Map.of(), BODY))
                .isInstanceOf(DeadLetterPublishException.class)
                .hasMessageContaining(TimeoutException.class.getName());
    }

    @Test
    void failsAndKeepsTheInterruptIfTheWaitIsInterrupted() throws Exception {
        doThrow(new InterruptedException()).when(channel).waitForConfirmsOrDie(anyLong());

        assertThatThrownBy(() -> publisher.publish("ex", "key", null, Map.of(), BODY))
                .isInstanceOf(DeadLetterPublishException.class).hasMessageContaining("interrupted");
        assertThat(Thread.currentThread().isInterrupted()).isTrue();
    }

    @Test
    void failsIfThePublishFails() throws Exception {
        doThrow(new IOException("closed")).when(channel)
                .basicPublish(any(), any(), anyBoolean(), any(), any());

        assertThatThrownBy(() -> publisher.publish("ex", "key", null, Map.of(), BODY))
                .isInstanceOf(DeadLetterPublishException.class);
    }

    @Test
    void failsIfTheBrokerCannotBeReached() {
        doThrow(new AmqpIOException(new IOException("refused: secret"))).when(operations).execute(any());

        assertThatThrownBy(() -> publisher.publish("ex", "key", null, Map.of(), BODY))
                .isInstanceOf(DeadLetterPublishException.class).hasNoCause()
                .hasMessageContaining(AmqpIOException.class.getName()).hasMessageNotContaining("secret");
    }

    @Test
    void checksItsArguments() {
        assertThatCode(() -> new RabbitConfirmedPublisher(operations, Duration.ofSeconds(1))).doesNotThrowAnyException();
        assertThatThrownBy(() -> new RabbitConfirmedPublisher(null, Duration.ofSeconds(1)))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new RabbitConfirmedPublisher(operations, null))
                .isInstanceOf(NullPointerException.class);
    }

    private static long anyLong() {
        return org.mockito.ArgumentMatchers.anyLong();
    }
}
