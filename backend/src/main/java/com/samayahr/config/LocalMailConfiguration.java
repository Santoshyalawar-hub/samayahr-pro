package com.samayahr.config;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.Arrays;

/** Logs outgoing messages during local development instead of connecting to SMTP. */
@Configuration
@Profile("local")
public class LocalMailConfiguration {
    private static final Logger log = LoggerFactory.getLogger(LocalMailConfiguration.class);

    @Bean
    public JavaMailSender localJavaMailSender() {
        return new JavaMailSenderImpl() {
            @Override
            public void send(SimpleMailMessage message) {
                log.info("Local email generated; message content and recipient suppressed");
            }

            @Override
            public void send(SimpleMailMessage... messages) {
                Arrays.stream(messages).forEach(this::send);
            }

            @Override
            public void send(MimeMessage message) {
                log.info("Local email generated; message content and recipient suppressed");
            }

            @Override
            public void send(MimeMessage... messages) {
                Arrays.stream(messages).forEach(this::send);
            }
        };
    }
}

