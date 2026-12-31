package com.samayahr.config;

import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** Uses the configured Zoho SMTP transport for real mail in local development. */
@Configuration
@Profile("local")
public class LocalMailConfiguration {

    @Bean(name = "zohoMailSender")
    public JavaMailSender localJavaMailSender(
            @Value("${app.mail.zoho.host:}") String host,
            @Value("${app.mail.zoho.port:0}") int port,
            @Value("${app.mail.zoho.username:}") String username,
            @Value("${app.mail.zoho.password:}") String password) {
        return smtpSender(host, port, username, password);
    }

    @Bean(name = "gmailOtpMailSender")
    public JavaMailSender localGmailOtpMailSender(
            @Value("${app.mail.zoho.host:}") String host,
            @Value("${app.mail.zoho.port:0}") int port,
            @Value("${app.mail.zoho.username:}") String username,
            @Value("${app.mail.zoho.password:}") String password) {
        return smtpSender(host, port, username, password);
    }

    private JavaMailSender smtpSender(String host, int port, String username, String password) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host);
        sender.setPort(port);
        sender.setUsername(username);
        sender.setPassword(password);
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());
        Properties properties = sender.getJavaMailProperties();
        boolean implicitSsl = port == 465;
        properties.put("mail.smtp.auth", "true");
        properties.put("mail.smtp.ssl.enable", Boolean.toString(implicitSsl));
        properties.put("mail.smtp.starttls.enable", Boolean.toString(!implicitSsl));
        properties.put("mail.smtp.connectiontimeout", "10000");
        properties.put("mail.smtp.timeout", "10000");
        properties.put("mail.smtp.writetimeout", "10000");
        return sender;
    }
}
