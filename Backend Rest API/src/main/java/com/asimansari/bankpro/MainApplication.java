package com.asimansari.bankpro;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * This is the main class for the application
 * @author Asim Ansari
 * @since November 2024
 * */
@SpringBootApplication
@ConfigurationPropertiesScan("com.asimansari.bankpro.config")
public class MainApplication {

	public static void main(String[] args) {
		SpringApplication.run(MainApplication.class, args);



	}

}
