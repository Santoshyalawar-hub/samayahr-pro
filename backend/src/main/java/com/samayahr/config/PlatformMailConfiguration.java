package com.samayahr.config;

import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/** Platform-owned transports. Missing credentials do not prevent application startup. */
@Configuration
@Profile("!local")
public class PlatformMailConfiguration {
    @Bean(name = "zohoMailSender")
    public JavaMailSender zohoMailSender(
            @Value("${app.mail.zoho.host:}") String host,
            @Value("${app.mail.zoho.port:0}") int port,
            @Value("${app.mail.zoho.username:}") String username,
            @Value("${app.mail.zoho.password:}") String password) {
        return sender(host, port, username, password, true);
    }

    /** Reserved for OTP delivery integrations; business mail must use zohoMailSender. */
    @Bean(name = "gmailOtpMailSender")
    public JavaMailSender gmailOtpMailSender(
            @Value("${app.mail.gmail-otp.host:smtp.gmail.com}") String host,
            @Value("${app.mail.gmail-otp.port:587}") int port,
            @Value("${app.mail.gmail-otp.username:}") String username,
            @Value("${app.mail.gmail-otp.password:}") String password) {
        return sender(host, port, username, password, false);
    }

    private JavaMailSender sender(String host, int port, String username, String password, boolean ssl) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host);
        sender.setPort(port);
        sender.setUsername(username);
        sender.setPassword(password);
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());
        Properties properties = sender.getJavaMailProperties();
        properties.put("mail.smtp.auth", "true");
        properties.put("mail.smtp.ssl.enable", Boolean.toString(ssl));
        properties.put("mail.smtp.starttls.enable", Boolean.toString(!ssl));
        properties.put("mail.smtp.connectiontimeout", "5000");
        properties.put("mail.smtp.timeout", "5000");
        properties.put("mail.smtp.writetimeout", "5000");
        return sender;
    }
}
