package com.gancoldher;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 《冰冷的她在醒来之前》独立后端（local/gan-BSR/backend）。
 */
@SpringBootApplication
@EnableScheduling
public class ColdherApplication {

    public static void main(String[] args) {
        SpringApplication.run(ColdherApplication.class, args);
    }
}
