package com.exam_bank.community_service.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String AUTH_EVENTS_EXCHANGE = "auth.events";
    public static final String AUTH_PROFILE_SYNC_ROUTING_KEY = "auth.user.profile.sync";
    public static final String AUTH_PROFILE_SYNC_QUEUE = "community.auth.user-profile-sync.queue";

    @Bean
    public TopicExchange authEventsExchange(
            @Value("${auth.events.exchange:" + AUTH_EVENTS_EXCHANGE + "}") String exchangeName) {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public Queue authUserProfileSyncQueue(
            @Value("${auth.events.user-profile-sync.queue:" + AUTH_PROFILE_SYNC_QUEUE + "}") String queueName) {
        return new Queue(queueName, true);
    }

    @Bean
    public Binding authUserProfileSyncBinding(
            Queue authUserProfileSyncQueue,
            TopicExchange authEventsExchange,
            @Value("${auth.events.user-profile-sync-routing-key:" + AUTH_PROFILE_SYNC_ROUTING_KEY
                    + "}") String routingKey) {
        return BindingBuilder.bind(authUserProfileSyncQueue)
                .to(authEventsExchange)
                .with(routingKey);
    }

    @Bean
    public JacksonJsonMessageConverter jacksonJsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
