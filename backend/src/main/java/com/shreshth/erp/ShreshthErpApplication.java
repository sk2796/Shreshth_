package com.shreshth.erp;

import com.shreshth.erp.platform.LocalPostgresManager;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class ShreshthErpApplication {

    public static void main(String[] args) {
        LocalPostgresManager.ensureStartedIfConfigured();
        SpringApplication.run(ShreshthErpApplication.class, args);
    }
}
