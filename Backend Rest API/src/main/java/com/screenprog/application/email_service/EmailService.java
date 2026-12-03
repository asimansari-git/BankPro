package com.screenprog.application.email_service;

import com.screenprog.application.repo.CustomerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


@Service //will be used for email verifications
public class EmailService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailService.class);
    private static final ExecutorService MAIL_EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

    @Autowired
    private JavaMailSender mailSender;
    @Autowired
    private OtpService otpService;
    @Autowired
    private CustomerRepository customerRepository;

    public void sendEmail(EmailDTO emailDTO) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(emailDTO.to());
        message.setSubject(emailDTO.subject());
        message.setText(emailDTO.text());
        mailSender.send(message);
    }

    public void sendEmailAsync(EmailDTO emailDTO) {
        MAIL_EXECUTOR.submit(() -> {
            try {
                sendEmail(emailDTO);
            } catch (Exception e) {
                LOGGER.error("Failed to send email to {}", emailDTO.to(), e);
            }
        });
    }

    public String sendOTP(String email) {
        return sendOTP(email, OtpService.OtpPurpose.REGISTRATION);
    }

    public String sendOTP(String email, OtpService.OtpPurpose purpose) {
        SimpleMailMessage message = new SimpleMailMessage();
        String otp = otpService.generateOtp(email, purpose);
        if (otp == null) {
            return "OTP already sent";
        }
        message.setTo(email);
        message.setSubject("Your OTP");
        message.setText("Your OTP for email verification  : " + otp);

        MAIL_EXECUTOR.submit(() -> {
            try {
                mailSender.send(message);
            } catch (Exception e) {
                LOGGER.error("Failed to send OTP email to {}; rolling back OTP", email, e);
                otpService.clearOtp(email, purpose);
            }
        });

        return "OTP sent successfully";
    }


}
